import test from "node:test";
import { spawn, spawnSync } from "node:child_process";
import { generateKeyPairSync } from "node:crypto";
import net from "node:net";
import assert from "node:assert/strict";
import {
  accountDeletionTombstoneId,
  isRecentlyAuthenticated,
} from "./account-deletion.js";

const NOW = Date.parse("2027-01-01T10:00:00.000Z");

test("recent Firebase authentication is accepted", () => {
  assert.equal(isRecentlyAuthenticated(NOW / 1000, NOW), true);
  assert.equal(isRecentlyAuthenticated(NOW / 1000 - 299, NOW), true);
  assert.equal(isRecentlyAuthenticated(NOW / 1000 - 300, NOW), true);
});

test("stale, missing and future Firebase authentication are rejected", () => {
  assert.equal(isRecentlyAuthenticated(NOW / 1000 - 301, NOW), false);
  assert.equal(isRecentlyAuthenticated(undefined, NOW), false);
  assert.equal(isRecentlyAuthenticated(null, NOW), false);
  assert.equal(isRecentlyAuthenticated(NOW / 1000 + 1, NOW), false);
});

test("deletion tombstone IDs are deterministic hashes, not raw Firebase UIDs", () => {
  const id = accountDeletionTombstoneId("firebase-uid-123");
  assert.match(id, /^[a-f0-9]{64}$/);
  assert.equal(id, accountDeletionTombstoneId("firebase-uid-123"));
  assert.notEqual(id, "firebase-uid-123");
  assert.notEqual(id, accountDeletionTombstoneId("another-uid"));
});

test("empty Firebase UID cannot create a deletion tombstone", () => {
  assert.throws(() => accountDeletionTombstoneId(" "));
  assert.throws(() => accountDeletionTombstoneId(null));
});

import {
  createDeletionRequestToken,
  deletionRequestDocumentId,
  isValidPendingDeletionRequest,
} from "./account-deletion.js";

test("external deletion token is random, URL-safe and never used as its document ID", () => {
  const first = createDeletionRequestToken();
  const second = createDeletionRequestToken();
  assert.match(first, /^[A-Za-z0-9_-]{43}$/);
  assert.notEqual(first, second);
  const documentId = deletionRequestDocumentId(first);
  assert.match(documentId, /^[a-f0-9]{64}$/);
  assert.notEqual(documentId, first);
  assert.equal(documentId, deletionRequestDocumentId(first));
});

test("external deletion token hash rejects malformed tokens", () => {
  assert.throws(() => deletionRequestDocumentId(""));
  assert.throws(() => deletionRequestDocumentId("short"));
  assert.throws(() => deletionRequestDocumentId(null));
});

test("only pending external deletion requests with a future expiry are valid", () => {
  const now = Date.parse("2027-01-01T10:00:00.000Z");
  assert.equal(isValidPendingDeletionRequest({
    uid: "firebase-uid",
    status: "PENDING",
    expiresAt: new Date(now + 60_000),
  }, now), true);
  assert.equal(isValidPendingDeletionRequest({
    uid: "firebase-uid",
    status: "PROCESSING",
    expiresAt: new Date(now + 60_000),
  }, now), false);
  assert.equal(isValidPendingDeletionRequest({
    uid: "firebase-uid",
    status: "PENDING",
    expiresAt: new Date(now),
  }, now), false);
  assert.equal(isValidPendingDeletionRequest({
    uid: "",
    status: "PENDING",
    expiresAt: new Date(now + 60_000),
  }, now), false);
  assert.equal(isValidPendingDeletionRequest({
    uid: "firebase-uid",
    status: "PENDING",
    expiresAt: { toMillis: () => now + 60_000 },
  }, now), true);
});

import {
  isExactHttpsOrigin,
  isHttpsPageUrl,
} from "./account-deletion.js";

test("CORS accepts only an exact HTTPS origin without path, wildcard or credentials", () => {
  assert.equal(isExactHttpsOrigin("https://smrutiranjandev0p.github.io"), true);
  assert.equal(isExactHttpsOrigin("https://example.com"), true);
  assert.equal(isExactHttpsOrigin("http://example.com"), false);
  assert.equal(isExactHttpsOrigin("https://example.com/"), false);
  assert.equal(isExactHttpsOrigin("https://example.com/path"), false);
  assert.equal(isExactHttpsOrigin("*"), false);
  assert.equal(isExactHttpsOrigin("https://user:pass@example.com"), false);
  assert.equal(isExactHttpsOrigin(""), false);
});

test("external deletion page URL must be HTTPS without embedded query or fragment", () => {
  assert.equal(isHttpsPageUrl("https://example.com/SYMPHONY/account-deletion/"), true);
  assert.equal(isHttpsPageUrl("http://example.com/account-deletion/"), false);
  assert.equal(isHttpsPageUrl("https://example.com/account-deletion/?token=x"), false);
  assert.equal(isHttpsPageUrl("https://example.com/account-deletion/#confirm"), false);
  assert.equal(isHttpsPageUrl("javascript:alert(1)"), false);
  assert.equal(isHttpsPageUrl(""), false);
});

test("server startup validates the configured CORS origin before initializing Firebase", () => {
  const serverPath = new URL("./server.js", import.meta.url);
  const result = spawnSync(
    process.execPath,
    [serverPath.pathname],
    {
      encoding: "utf8",
      env: {
        ...process.env,
        FIREBASE_PROJECT_ID: "symphony-test-project",
        RTDN_AUDIENCE: "https://symphony-test.example.com/rtdn",
        RTDN_SERVICE_ACCOUNT_EMAIL: "rtdn-test@symphony-test-project.iam.gserviceaccount.com",
        ACCOUNT_DELETION_ALLOWED_ORIGIN: "https://example.com/account-deletion/",
      },
    },
  );

  assert.notEqual(result.status, 0);
  assert.match(result.stderr, /ACCOUNT_DELETION_ALLOWED_ORIGIN must be an exact HTTPS origin/);
  assert.doesNotMatch(result.stderr, /Cannot access 'ACCOUNT_DELETION_ALLOWED_ORIGIN'/);
  assert.doesNotMatch(result.stderr, /FIREBASE_SERVICE_ACCOUNT_JSON/);
});

test("billing server starts with valid Firebase and account-deletion configuration", async (t) => {
  const portServer = net.createServer();
  await new Promise((resolve, reject) => {
    portServer.once("error", reject);
    portServer.listen(0, "127.0.0.1", resolve);
  });
  const address = portServer.address();
  assert.ok(address && typeof address === "object");
  const port = address.port;
  await new Promise((resolve) => portServer.close(resolve));

  const { privateKey } = generateKeyPairSync("rsa", { modulusLength: 2048 });
  const serviceAccount = {
    type: "service_account",
    project_id: "symphony-ci-test",
    private_key_id: "test-key",
    private_key: privateKey.export({ type: "pkcs8", format: "pem" }),
    client_email: "symphony-ci@symphony-ci-test.iam.gserviceaccount.com",
    client_id: "123456789",
    token_uri: "https://oauth2.googleapis.com/token",
  };

  const child = spawn(process.execPath, [new URL("./server.js", import.meta.url).pathname], {
    env: {
      ...process.env,
      PORT: String(port),
      FIREBASE_PROJECT_ID: serviceAccount.project_id,
      FIREBASE_SERVICE_ACCOUNT_JSON: JSON.stringify(serviceAccount),
      PLAY_API_SERVICE_ACCOUNT_JSON: JSON.stringify(serviceAccount),
      RTDN_AUDIENCE: "https://symphony-ci-test.example.com/rtdn",
      RTDN_SERVICE_ACCOUNT_EMAIL: serviceAccount.client_email,
      ACCOUNT_DELETION_ALLOWED_ORIGIN: "https://symphony-ci-test.github.io",
      ACCOUNT_DELETION_WEB_URL: "https://symphony-ci.github.io/account-deletion/",
      SYMPHONY_PLUS_PURCHASES_ENABLED: "false",
    },
    stdio: ["ignore", "pipe", "pipe"],
  });

  t.after(() => {
    if (!child.killed) child.kill("SIGTERM");
  });

  let stderr = "";
  child.stderr.on("data", (chunk) => { stderr += chunk.toString(); });
  await new Promise((resolve, reject) => {
    const timeout = setTimeout(() => reject(new Error(
      "Billing server did not start within 10 seconds. " + stderr,
    )), 10_000);
    timeout.unref();
    child.stdout.on("data", (chunk) => {
      if (chunk.toString().includes("SYMPHONY billing verifier listening")) {
        clearTimeout(timeout);
        resolve();
      }
    });
    child.once("error", (error) => {
      clearTimeout(timeout);
      reject(error);
    });
    child.once("exit", (code, signal) => {
      clearTimeout(timeout);
      reject(new Error(
        "Billing server exited before becoming ready (code=" + code + ", signal=" + signal + "). " + stderr,
      ));
    });
  });

  const response = await fetch("http://127.0.0.1:" + port + "/healthz");
  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), { ok: true, service: "symphony-billing" });
});
