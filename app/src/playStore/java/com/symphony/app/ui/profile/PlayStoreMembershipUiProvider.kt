package com.symphony.app.ui.profile

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.annotation.Keep
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesResponseListener
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryProductDetailsResult
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.ProductDetailsResponseListener
import com.google.firebase.auth.FirebaseAuth
import com.symphony.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest

private const val SUBSCRIPTION_PRODUCT_ID = "symphony_plus"
private const val MONTHLY_BASE_PLAN_ID = "monthly"
private const val ANNUAL_BASE_PLAN_ID = "annual"

private data class StorePlan(
    val basePlanId: String,
    val productDetails: ProductDetails,
    val offerToken: String,
    val formattedPrice: String,
    val billingPeriod: String,
) {
    val title: String
        get() = when (basePlanId) {
            MONTHLY_BASE_PLAN_ID -> "Monthly"
            ANNUAL_BASE_PLAN_ID -> "Annual"
            else -> basePlanId
        }

    val periodLabel: String
        get() = when (billingPeriod) {
            "P1M" -> "per month"
            "P1Y" -> "per year"
            else -> billingPeriod
        }
}

@Keep
class PlayStoreMembershipUiProvider : MembershipUiProvider {
    @Composable
    override fun Content(accountUid: String?) {
        PlayStoreMembershipCard(accountUid)
    }
}

@Composable
private fun PlayStoreMembershipCard(accountUid: String?) {
    val isAccountSignedIn = accountUid != null
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apiBaseUrl = BuildConfig.SYMPHONY_BILLING_API_URL.trim().trimEnd('/')
    val backendConfigured = apiBaseUrl.startsWith("https://", ignoreCase = true)
    val newPurchasesEnabled = BuildConfig.SYMPHONY_PLUS_PURCHASES_ENABLED

    var billingReady by remember { mutableStateOf(false) }
    var plans by remember { mutableStateOf<List<StorePlan>>(emptyList()) }
    var isActive by remember { mutableStateOf(false) }
    var serverPurchasesEnabled by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember {
        mutableStateOf("Connecting to Google Play…")
    }

    val purchaseUpdateHandlerState = rememberUpdatedState<(BillingResult, List<Purchase>?) -> Unit> { billingResult, purchases ->
            when (billingResult.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    val completed = purchases.orEmpty()
                    if (completed.isEmpty()) {
                        statusMessage = "Google Play did not return a purchase to verify."
                    } else {
                        completed.forEach { purchase ->
                            when (purchase.purchaseState) {
                                Purchase.PurchaseState.PENDING -> {
                                    statusMessage = "Payment is pending. Membership will activate after Google confirms payment."
                                }
                                Purchase.PurchaseState.PURCHASED -> {
                                    if (purchase.productsList.none { it.productId == SUBSCRIPTION_PRODUCT_ID }) {
                                        statusMessage = "The returned purchase does not match SYMPHONY Plus."
                                    } else {
                                        scope.launch {
                                            isBusy = true
                                            statusMessage = "Verifying your purchase securely…"
                                            try {
                                                val active = verifyPurchase(context, apiBaseUrl, purchase, accountUid ?: throw IllegalStateException("Sign in to your SYMPHONY account before purchasing."))
                                                isActive = active
                                                statusMessage = if (active) {
                                                    "Your SYMPHONY Plus membership is verified."
                                                } else {
                                                    "The purchase has not been verified as active. No membership access was granted."
                                                }
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (_: Exception) {
                                                statusMessage = "The purchase could not be verified. No membership access was granted. Use Restore after checking your connection."
                                            } finally {
                                                isBusy = false
                                            }
                                        }
                                    }
                                }
                                else -> statusMessage = "The purchase is not complete."
                            }
                        }
                    }
                }
                BillingClient.BillingResponseCode.USER_CANCELED -> {
                    statusMessage = "Purchase cancelled."
                }
                else -> {
                    statusMessage = "Google Play could not complete the purchase. Try again."
                }
            }
        }

    val billingClient = remember(context) {
        BillingClient.newBuilder(context.applicationContext)
            .setListener(
                PurchasesUpdatedListener { result, purchases ->
                    purchaseUpdateHandlerState.value(result, purchases)
                },
            )
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .build(),
            )
            .enableAutoServiceReconnection()
            .build()
    }

    DisposableEffect(billingClient) {
        var disposed = false
        billingClient.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (disposed) return
                    if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                        billingReady = false
                        statusMessage = "Google Play Billing is unavailable on this device."
                        return
                    }

                    billingReady = true
                    querySubscriptionPlans(billingClient) { foundPlans, error ->
                        if (disposed) return@querySubscriptionPlans
                        plans = foundPlans
                        if (error != null) statusMessage = error
                        else if (foundPlans.isEmpty()) {
                            statusMessage = "Subscription plans are not published or available in Google Play yet."
                        } else {
                            statusMessage = if (backendConfigured) {
                                "Choose a subscription plan. Purchases are verified by SYMPHONY's server."
                            } else {
                                "Plans are visible, but secure purchase verification is not connected yet."
                            }
                        }
                    }

                }

                override fun onBillingServiceDisconnected() {
                    if (!disposed) {
                        billingReady = false
                        statusMessage = "Google Play disconnected. It will reconnect when needed."
                    }
                }
            },
        )
        onDispose {
            disposed = true
            billingClient.endConnection()
        }
    }

    androidx.compose.runtime.LaunchedEffect(accountUid, billingReady) {
        // Never carry one account's cached membership into another account.
        isActive = false
        serverPurchasesEnabled = false
        if (accountUid == null) {
            statusMessage = "Sign in to your SYMPHONY account to check membership."
            return@LaunchedEffect
        }
        if (!billingReady || !backendConfigured) return@LaunchedEffect

        try {
            val entitlement = fetchEntitlement(apiBaseUrl, accountUid)
            isActive = entitlement.active
            serverPurchasesEnabled = entitlement.purchasesEnabled
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            statusMessage = "Could not refresh membership status. Try Restore."
        }

        queryOwnedPurchases(billingClient) { owned ->
            owned.filter {
                it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                    it.productsList.any { product -> product.productId == SUBSCRIPTION_PRODUCT_ID }
            }.forEach { purchase ->
                scope.launch {
                    try {
                        isActive = verifyPurchase(context, apiBaseUrl, purchase, accountUid)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        statusMessage = "A previous purchase could not be verified. Use Restore to retry."
                    }
                }
            }
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val latestAccountUid = rememberUpdatedState(accountUid)
    val latestBillingReady = rememberUpdatedState(billingReady)
    val latestBackendConfigured = rememberUpdatedState(backendConfigured)

    DisposableEffect(lifecycleOwner, billingClient) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (
                event == androidx.lifecycle.Lifecycle.Event.ON_RESUME &&
                latestBillingReady.value &&
                latestBackendConfigured.value
            ) {
                val expectedUid = latestAccountUid.value ?: return@LifecycleEventObserver
                scope.launch {
                    serverPurchasesEnabled = false
                    try {
                        val entitlement = fetchEntitlement(apiBaseUrl, expectedUid)
                        isActive = entitlement.active
                        serverPurchasesEnabled = entitlement.purchasesEnabled
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Fail closed. The checkout button stays disabled until the server is reachable.
                        serverPurchasesEnabled = false
                        statusMessage = "Could not refresh subscription availability. New purchases remain disabled."
                    }
                }
                queryOwnedPurchases(billingClient) { owned ->
                    owned.filter {
                        it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                            it.productsList.any { product -> product.productId == SUBSCRIPTION_PRODUCT_ID }
                    }.forEach { purchase ->
                        scope.launch {
                            try {
                                isActive = verifyPurchase(context, apiBaseUrl, purchase, expectedUid)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                statusMessage = "A purchase could not be refreshed. Use Restore to retry."
                            }
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val purchaseEnabled = newPurchasesEnabled &&
        serverPurchasesEnabled &&
        billingReady &&
        backendConfigured &&
        isAccountSignedIn &&
        !isBusy &&
        plans.isNotEmpty()

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Membership & billing", style = MaterialTheme.typography.titleSmall)
                    Text("SYMPHONY Plus", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Text(
                if (isActive) "Membership status: Active and verified"
                else "Membership status: No active subscription verified",
                style = MaterialTheme.typography.bodyMedium,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (plans.isEmpty()) {
                Text(
                    statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                plans.forEach { plan ->
                    Button(
                        onClick = {
                            if (!purchaseEnabled) return@Button
                            val firebaseUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
                            if (firebaseUser == null || firebaseUser.uid != accountUid) {
                                statusMessage = "Your SYMPHONY account changed. Reopen Profile and try again."
                                return@Button
                            }
                            isBusy = true
                            statusMessage = "Confirming subscription availability…"
                            scope.launch {
                                try {
                                    // Re-check the backend switch immediately before opening paid checkout.
                                    val entitlement = fetchEntitlement(apiBaseUrl, firebaseUser.uid)
                                    isActive = entitlement.active
                                    serverPurchasesEnabled = entitlement.purchasesEnabled
                                    if (!newPurchasesEnabled || !entitlement.purchasesEnabled) {
                                        statusMessage = "New subscriptions are currently disabled. No checkout was opened."
                                        return@launch
                                    }
                                    val currentUser = FirebaseAuth.getInstance().currentUser
                                    if (currentUser == null || currentUser.uid != accountUid) {
                                        statusMessage = "Your SYMPHONY account changed. Reopen Profile and try again."
                                        return@launch
                                    }
                                    val activity = context.findActivity()
                                    if (activity == null || activity.isFinishing || activity.isDestroyed) {
                                        statusMessage = "Could not open Google Play from this screen."
                                        return@launch
                                    }
                                    val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                                        .setProductDetails(plan.productDetails)
                                        .setOfferToken(plan.offerToken)
                                        .build()
                                    val flowParams = BillingFlowParams.newBuilder()
                                        .setProductDetailsParamsList(listOf(productParams))
                                        .setObfuscatedAccountId(obfuscatedAccountId(currentUser.uid))
                                        .build()
                                    val result = billingClient.launchBillingFlow(activity, flowParams)
                                    if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                                        statusMessage = "Google Play could not start the purchase. Try again."
                                    } else {
                                        statusMessage = "Complete your purchase in Google Play."
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    serverPurchasesEnabled = false
                                    statusMessage = "Could not confirm that new subscriptions are available. No checkout was opened. Try again."
                                } finally {
                                    isBusy = false
                                }
                            }
                        },
                        enabled = purchaseEnabled,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("${plan.title} · ${plan.formattedPrice} ${plan.periodLabel}")
                    }
                }
            }

            if (plans.isNotEmpty()) {
                Text(
                    "Subscriptions renew automatically for the selected billing period until cancelled. You can manage or cancel your subscription in Google Play. The displayed price is supplied by Google Play for your region.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!isAccountSignedIn) {
                Text(
                    "Sign in to your SYMPHONY account to connect a purchase to your account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (!newPurchasesEnabled) {
                Text(
                    "New SYMPHONY Plus subscriptions are not open yet. The benefits will appear here after they are approved. You can still restore or manage an existing subscription.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (!serverPurchasesEnabled) {
                Text(
                    "New subscriptions are currently disabled by the SYMPHONY account service. You can still restore or manage an existing subscription.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (!backendConfigured) {
                Text(
                    "Purchases are disabled until the secure subscription verification service is configured.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        if (!isAccountSignedIn || !backendConfigured || !billingReady) return@OutlinedButton
                        isBusy = true
                        statusMessage = "Checking purchases with Google Play…"
                        queryOwnedPurchases(billingClient) { owned ->
                            scope.launch {
                                try {
                                    val expectedUid = accountUid
                                        ?: throw IllegalStateException("Sign in to your SYMPHONY account first.")
                                    val purchased = owned.filter {
                                        it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                                            it.productsList.any { product -> product.productId == SUBSCRIPTION_PRODUCT_ID }
                                    }
                                    purchased.forEach { purchase ->
                                        verifyPurchase(context, apiBaseUrl, purchase, expectedUid)
                                    }
                                    val entitlement = fetchEntitlement(apiBaseUrl, expectedUid)
                                    isActive = entitlement.active
                                    serverPurchasesEnabled = entitlement.purchasesEnabled
                                    statusMessage = if (isActive) {
                                        "Your active SYMPHONY Plus membership has been restored."
                                    } else {
                                        "No active SYMPHONY Plus subscription was found."
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    statusMessage = "Restore could not be completed. Check your connection and retry."
                                } finally {
                                    isBusy = false
                                }
                            }
                        }
                    },
                    enabled = isAccountSignedIn && backendConfigured && billingReady && !isBusy,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Restore")
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(
                                "https://play.google.com/store/account/subscriptions?package=${context.packageName}&sku=$SUBSCRIPTION_PRODUCT_ID",
                            ),
                        )
                        runCatching { context.startActivity(intent) }
                            .onFailure { statusMessage = "Could not open Google Play subscription management." }
                    },
                    enabled = isAccountSignedIn,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Manage")
                }
            }
        }
    }
}

private fun querySubscriptionPlans(
    billingClient: BillingClient,
    onResult: (List<StorePlan>, String?) -> Unit,
) {
    val product = QueryProductDetailsParams.Product.newBuilder()
        .setProductId(SUBSCRIPTION_PRODUCT_ID)
        .setProductType(BillingClient.ProductType.SUBS)
        .build()
    val params = QueryProductDetailsParams.newBuilder()
        .setProductList(listOf(product))
        .build()

    billingClient.queryProductDetailsAsync(
        params,
        ProductDetailsResponseListener { result, queryResult: QueryProductDetailsResult ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                onResult(emptyList(), "Google Play could not load subscription plans.")
                return@ProductDetailsResponseListener
            }

            val details = queryResult.productDetailsList
                .firstOrNull { it.productId == SUBSCRIPTION_PRODUCT_ID }
                ?: run {
                    onResult(emptyList(), null)
                    return@ProductDetailsResponseListener
                }

            val offers = details.subscriptionOfferDetails.orEmpty()
            val plans = listOf(MONTHLY_BASE_PLAN_ID, ANNUAL_BASE_PLAN_ID).mapNotNull { basePlanId ->
                val matchingOffers = offers.filter { it.basePlanId == basePlanId }
                // Do not silently select promotional or introductory offers.
                val offer = matchingOffers.firstOrNull { it.offerId == null }
                    ?: return@mapNotNull null
                val expectedPeriod = if (basePlanId == MONTHLY_BASE_PLAN_ID) "P1M" else "P1Y"
                val recurringPhase = offer.pricingPhases.pricingPhaseList.lastOrNull()
                    ?.takeIf { it.billingPeriod == expectedPeriod }
                    ?: return@mapNotNull null
                StorePlan(
                    basePlanId = basePlanId,
                    productDetails = details,
                    offerToken = offer.offerToken,
                    formattedPrice = recurringPhase.formattedPrice,
                    billingPeriod = recurringPhase.billingPeriod,
                )
            }
            onResult(plans, null)
        },
    )
}

private fun queryOwnedPurchases(
    billingClient: BillingClient,
    onResult: (List<Purchase>) -> Unit,
) {
    val params = QueryPurchasesParams.newBuilder()
        .setProductType(BillingClient.ProductType.SUBS)
        .build()
    billingClient.queryPurchasesAsync(
        params,
        PurchasesResponseListener { result, purchases ->
            onResult(
                if (result.responseCode == BillingClient.BillingResponseCode.OK) purchases else emptyList(),
            )
        },
    )
}

private data class EntitlementResponse(
    val active: Boolean,
    val purchasesEnabled: Boolean,
)

private suspend fun fetchEntitlement(apiBaseUrl: String, expectedUid: String): EntitlementResponse {
    val user = FirebaseAuth.getInstance().currentUser
        ?: throw IllegalStateException("Sign in to a SYMPHONY account first.")
    if (user.uid != expectedUid) throw IllegalStateException("The active SYMPHONY account changed.")
    val idToken = user.getIdToken(false).await().token
        ?: throw IllegalStateException("Firebase did not return an account token.")
    val request = Request.Builder()
        .url("$apiBaseUrl/v1/entitlements/me")
        .header("Authorization", "Bearer $idToken")
        .get()
        .build()
    return withContext(Dispatchers.IO) {
        OkHttpClient().newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Entitlement lookup failed.")
            val body = JSONObject(response.body?.string().orEmpty())
            EntitlementResponse(
                active = body.optBoolean("active"),
                purchasesEnabled = body.optBoolean("purchasesEnabled"),
            )
        }
    }
}

private suspend fun verifyPurchase(
    context: Context,
    apiBaseUrl: String,
    purchase: Purchase,
    expectedUid: String,
): Boolean {
    if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return false
    val user = FirebaseAuth.getInstance().currentUser
        ?: throw IllegalStateException("Sign in to your SYMPHONY account before restoring membership.")
    if (user.uid != expectedUid) {
        throw IllegalStateException("The active SYMPHONY account changed. Reopen Profile and try again.")
    }
    val idToken = user.getIdToken(false).await().token
        ?: throw IllegalStateException("Firebase did not return an account token.")
    val payload = JSONObject()
        .put("purchaseToken", purchase.purchaseToken)
        .put("packageName", context.packageName)
        .toString()
    val request = Request.Builder()
        .url("$apiBaseUrl/v1/subscriptions/verify")
        .header("Authorization", "Bearer $idToken")
        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

    return withContext(Dispatchers.IO) {
        OkHttpClient().newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("Subscription verification was rejected.")
            JSONObject(body).optBoolean("active")
        }
    }
}

private fun obfuscatedAccountId(uid: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(uid.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
        .take(64)

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
