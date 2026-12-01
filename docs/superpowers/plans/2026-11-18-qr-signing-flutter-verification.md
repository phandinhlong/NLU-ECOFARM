# QR Signing + Flutter Verification Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Sign every EcoFarm QR label with Ed25519 on the backend and verify it in the Flutter app before showing trace data, with a real on-chain Merkle-root check.

**Architecture:** Backend keeps an Ed25519 private key (env/KMS) and signs a canonical `EF1` payload stored per QR label. The app embeds/fetches public keys, verifies the signature offline, then calls the public trace API, compares the signed payload/root, and calls a verify endpoint that reads the anchor transaction calldata from Besu/Polygon and compares the Merkle root. Invalid signatures never reach trace rendering.

**Tech Stack:** Java 17, Jakarta EE 10 (JAX-RS/CDI), JPA, Liquibase, PostgreSQL, web3j 4.10, ZXing, OpenPDF, Flutter 3.41/Dart 3.11, `mobile_scanner`, `cryptography`, `dio`, `app_links`.

**Spec:** `docs/superpowers/specs/2026-11-18-qr-signing-flutter-verification-design.md`

## Global Constraints

- QR payload v1: `EF1|1|{kid}|{code}|{batchCode}|{serial}|{root_b64url}|{iat}` with `|` separators.
- Signature is Ed25519 over the exact UTF-8 payload string; `root_b64url` is the 32-byte Merkle root, not hex.
- Public key in the app; private key never leaves backend env/KMS, never enters git, APK, logs, or DB.
- Invalid signature: app shows invalid QR and must not call the trace API.
- `GET /public/trace/{code}` returns `authenticity` with the stored payload/signature.
- `POST /public/trace/{code}/verify` returns `MATCH` only after reading the anchor tx calldata from chain and comparing `merkleRoot`; `UNAVAILABLE` must never be rendered as verified.
- Existing anchors store JSON in tx calldata (self-transfer); verification must read `eth_getTransactionByHash.input`, not a contract call. Keep the contract call only as a fallback when `contractAddress` is set.
- Do not run `git add -A` or plain `git commit`: the parent repo has unrelated staged work. If committing, use `git commit --only <exact paths>`.
- Backend: Java 17, `./mvnw`; no new runtime dependency for Ed25519 (JDK native).
- Flutter: `flutter analyze` and `flutter test` must pass; no secrets in `lib/`.

## Review Focus

- A copied/edited QR payload (`code`, `batch`, `serial`, `root`, `iat`) must fail signature verification before any API call.
- A valid signature for batch A must not render batch B data: API payload and root must be byte/hex-equal to the QR token.
- A chain/RPC failure or unconfirmed anchor must render `UNAVAILABLE`/`PENDING`, never `VERIFIED`.
- Legacy labels without `p`/`s` must still trace, clearly marked `LEGACY_UNSIGNED`, not rejected as fake.
- A batch re-anchor or stale snapshot must fail closed (`STALE`/`MISMATCH`), not silently verify against the latest root.

---

## File Structure

### Backend

```text
ecofarm_backend/src/main/java/jakarta/ecofarm_backend/
  common/dto/response/AuthenticityInfo.java          (new)
  common/dto/response/PublicTrace.java               (modify: authenticity)
  common/dto/response/VerifyResult.java              (modify: signature/chain fields)
  common/enums/ErrorCode.java                        (modify: QR_SIGNING_NOT_READY)
  infrastructure/persistence/entity/QrCode.java      (modify: signing columns)
  infrastructure/persistence/entity/Anchor.java      (no change)
  infrastructure/service/AnchorService.java          (modify: merge)
  infrastructure/service/impl/AnchorServiceImpl.java (modify: merge)
  infrastructure/persistence/repository/AnchorRepository.java (modify: merge)
  infrastructure/persistence/repository/impl/AnchorRepositoryImpl.java (modify: merge)
  infrastructure/service/impl/BlockchainAnchoringServiceImpl.java (modify: link snapshot + per-chain confirmations)
  modules/blockchain/client/BlockchainClient.java    (modify: getTransactionInput)
  modules/blockchain/client/BesuClient.java          (modify: getTransactionInput)
  modules/blockchain/client/PolygonClient.java       (modify: getTransactionInput)
  modules/blockchain/facade/impl/VerificationFacadeImpl.java (modify: use TraceFacade)
  modules/packaging/service/QrTokenCodec.java        (new)
  modules/packaging/service/QrSigningKeyRegistry.java (new interface)
  modules/packaging/service/QrSigningKeyRegistryImpl.java (new impl)
  modules/packaging/service/QrSigningService.java    (new interface)
  modules/packaging/service/QrSigningServiceImpl.java (new impl)
  modules/packaging/service/QrLabelExportService.java (modify: signed URL)
  modules/packaging/facade/impl/PackagingFacadeImpl.java (modify: sign at generation)
  modules/ver/repository/TraceData.java              (modify: snapshot/signature fields)
  modules/ver/repository/VerTraceRepository.java     (modify: populate fields)
  modules/ver/facade/impl/TraceFacadeImpl.java       (modify: authenticity, real chain verify, scan log)
  modules/ver/cache/AnchorRootCache.java             (modify: key by txHash; behavior)
  modules/ver/rest/QrKeyResource.java                (new)
  modules/ver/VerPublicApplication.java              (modify: register QrKeyResource)
src/main/resources/db/changes/006-qr-signing.sql     (new)
src/main/resources/db/changelog/db.changelog-master.xml (modify: include 006)
src/test/java/jakarta/ecofarm_backend/modules/packaging/service/QrTokenCodecTest.java (new)
src/test/java/jakarta/ecofarm_backend/modules/packaging/service/QrSigningServiceTest.java (new)
scripts/generate-qr-keys.sh                          (new)
```

### Flutter (`/home/wanmin/1.Work/03.Project/2026/qr_code_blockchain`)

```text
lib/main.dart
lib/app.dart
lib/core/app_config.dart
lib/core/api_client.dart
lib/core/app_theme.dart
lib/features/verify/data/models/authenticity_info.dart
lib/features/verify/data/models/public_trace.dart
lib/features/verify/data/models/verify_result.dart
lib/features/verify/data/trace_api.dart
lib/features/verify/domain/qr_token.dart
lib/features/verify/domain/qr_token_parser.dart
lib/features/verify/domain/qr_signature_verifier.dart
lib/features/verify/domain/qr_verification_service.dart
lib/features/verify/domain/verification_outcome.dart
lib/features/verify/presentation/scan_page.dart
lib/features/verify/presentation/result_page.dart
lib/features/verify/presentation/widgets/status_card.dart
lib/features/verify/presentation/widgets/batch_summary.dart
lib/features/verify/presentation/widgets/trace_timeline.dart
test/qr_token_parser_test.dart
test/qr_signature_verifier_test.dart
test/result_page_test.dart
```

---

### Task 1: QR token codec (pure Java + tests)

**Files:**
- Create: `ecofarm_backend/src/main/java/jakarta/ecofarm_backend/modules/packaging/service/QrTokenCodec.java`
- Test: `ecofarm_backend/src/test/java/jakarta/ecofarm_backend/modules/packaging/service/QrTokenCodecTest.java`

**Interfaces:**
- Produces:
  - `String buildPayload(String kid, String code, String batchCode, int serial, String rootHex, long iatSeconds)`
  - `byte[] sign(PrivateKey key, String payload)`
  - `boolean verify(PublicKey key, String payload, byte[] signature)`
  - `ParsedQr parse(String payload)`
  - `String base64Url(byte[])`, `byte[] base64UrlDecode(String)`
  - `String hexToBase64Url(String hex)`, `String base64UrlToHex(String value)`
  - `record ParsedQr(String kid, String code, String batchCode, int serial, String rootHex, long iat)`
- Uses JDK `Ed25519`, `Base64.getUrlEncoder().withoutPadding()`.

- [ ] **Step 1: Write failing tests** for round-trip, tampered payload, tampered signature, bad separator/charset, hex↔base64 root.
- [ ] **Step 2: Run `./mvnw -q -Dtest=QrTokenCodecTest test`; expect compile/test failure.**
- [ ] **Step 3: Implement `QrTokenCodec`** with strict validation (`code` 24 base62, `kid` `[a-z0-9-]{1,32}`, `batchCode` 1–64 printable chars excluding `|`/control — generated batch codes can exceed 32).
- [ ] **Step 4: Run test; expect PASS.**
- [ ] **Step 5: Commit only the two files (optional, `git commit --only`).**

---

### Task 2: Signing key registry + signing service + tests

**Files:**
- Create: `modules/packaging/service/QrSigningKeyRegistry.java` (interface)
- Create: `modules/packaging/service/QrSigningKeyRegistryImpl.java` (env/.env loader)
- Create: `modules/packaging/service/QrSigningService.java` (interface)
- Create: `modules/packaging/service/QrSigningServiceImpl.java` (Ed25519 impl)
- Test: `src/test/.../QrSigningServiceTest.java`
- Create: `scripts/generate-qr-keys.sh`

**Interfaces:**
- `QrSigningService.sign(String code, String batchCode, int serial, String rootHex, long iat) -> SignedQr`
- `QrSigningService.verify(String kid, String payload, String signatureBase64Url) -> boolean`
- `QrSigningService.knowsKey(String kid) -> boolean`
- `QrSigningKeyRegistry.activeKey() -> SigningKey(kid, PrivateKey, PublicKey)`
- `QrSigningKeyRegistry.findPublicKey(String kid) -> Optional<PublicKey>`
- `QrSigningKeyRegistry.publicKeys() -> List<PublicKeyInfo(kid, alg, publicKeyBase64Url, status)>`
- Config via `EnvConfig`: `QR_SIGNING_KID`, `QR_SIGNING_PRIVATE_KEY_B64` (PKCS#8 DER), `QR_SIGNING_PUBLIC_KEY_B64` (SPKI DER), `QR_SIGNING_PUBLIC_KEYS` (`kid:b64,kid:b64`).
- Missing key: `activeKey()` throws `IllegalStateException` with an actionable message.

- [ ] **Step 1: Write failing tests** using a generated in-memory Ed25519 keypair (no env).
- [ ] **Step 2: Run tests; expect failure.**
- [ ] **Step 3: Implement registry (CDI `@PostConstruct` + package-private test constructor) and service.**
- [ ] **Step 4: Run tests; expect PASS.**
- [ ] **Step 5: Add `scripts/generate-qr-keys.sh`** that emits private PKCS#8 base64, public SPKI base64, and raw 32-byte public key base64.

---

### Task 3: DB migration + entity/DTO fields

**Files:**
- Create: `src/main/resources/db/changes/006-qr-signing.sql`
- Modify: `src/main/resources/db/changelog/db.changelog-master.xml` (single active include)
- Modify: `infrastructure/persistence/entity/QrCode.java`
- Create: `common/dto/response/AuthenticityInfo.java`
- Modify: `common/dto/response/PublicTrace.java`
- Modify: `common/dto/response/VerifyResult.java`
- Modify: `common/enums/ErrorCode.java`
- Modify: `modules/ver/repository/TraceData.java`

**Interfaces:**
- `QrCode`: `getSigningKid()`, `getSignedPayload()`, `getSignature()`, `getSignedAt()`, `getSignatureAlg()`.
- `AuthenticityInfo`: `status`, `alg`, `kid`, `payload`, `signature`, `signedAt`.
- `VerifyResult` additions: `signature`, `signatureAlg`, `chain`, `chainId`, `contractAddress`, `confirmations`, `requiredConfirmations`, `snapshotId`.
- `TraceData` additions: `snapshotId`, `signingKid`, `signedPayload`, `signature`, `signedAt`, `signatureAlg`.

- [ ] **Step 1: Add SQL** (`ADD COLUMN IF NOT EXISTS`, index `(batch_id, merkle_root)`, no key table for v1).
- [ ] **Step 2: Wire the include** in `db.changelog-master.xml`; keep existing comments untouched.
- [ ] **Step 3: Update entity/DTOs/enum** `QR_SIGNING_NOT_READY(2015, ...)`.
- [ ] **Step 4: Compile** `./mvnw -q -DskipTests compile`.

---

### Task 4: Sign at issuance and render signed URL

**Files:**
- Modify: `modules/packaging/facade/impl/PackagingFacadeImpl.java`
- Modify: `modules/packaging/service/QrLabelExportService.java`

**Interfaces:**
- `QrLabelExportService.buildTraceUrl(String baseUrl, QrCode qr)` returns `/t/{code}` for legacy, `/t/{code}?p=...&s=...` for signed.
- `generateSerialBatch` loads the latest snapshot root, signs, sets entity fields.

- [ ] **Step 1: Add signing to `generateSerialBatch`**; throw `ConflictException(QR_SIGNING_NOT_READY)` if no snapshot/root.
- [ ] **Step 2: Change all PDF/ZPL/CSV URL calls** to the new overload; keep old `buildTraceUrl(base, code)` delegating for compatibility.
- [ ] **Step 3: Compile**; verify no call site still uses code-only for labels.

---

### Task 5: Trace authenticity + real chain verification

**Files:**
- Modify: `modules/ver/repository/VerTraceRepository.java`
- Modify: `modules/ver/facade/impl/TraceFacadeImpl.java`
- Modify: `modules/ver/cache/AnchorRootCache.java`
- Modify: `modules/blockchain/client/BlockchainClient.java`
- Modify: `modules/blockchain/client/BesuClient.java`
- Modify: `modules/blockchain/client/PolygonClient.java`

**Interfaces:**
- `BlockchainClient.getTransactionInput(String txHash) -> String` (hex calldata).
- `TraceFacadeImpl.doVerify` order: signature → payload fields → stored root → computed root → anchor → confirmations → tx input root.
- `AnchorRootCache` key: `chainId:txHash`.
- Anchor selection: has `txHash`, public chain preferred, latest id.

- [ ] **Step 1: Populate `TraceData`** with snapshot id and signature fields.
- [ ] **Step 2: Map `authenticity`** in `mapToResponse`.
- [ ] **Step 3: Implement signature/payload checks** in `doVerify`; `SIGNATURE_INVALID` and `MISMATCH`/`STALE`.
- [ ] **Step 4: Implement `getTransactionInput`** in both clients (`eth_getTransactionByHash.input`).
- [ ] **Step 5: Replace contract-only root read** with tx input JSON parse (`merkleRoot`, `snapshotId`, `batchId`); fallback to contract call only if `contractAddress` is set.
- [ ] **Step 6: Add live confirmations** (`client.getConfirmations`) and `PENDING` when below `requiredConfirmations`.
- [ ] **Step 7: Fix cache key** and set all new `VerifyResult` fields.
- [ ] **Step 8: Compile and add a focused unit test** for payload-to-root comparison if feasible.

---

### Task 6: Fix anchor ↔ snapshot linking + confirmations

**Files:**
- Modify: `infrastructure/service/impl/BlockchainAnchoringServiceImpl.java`
- Modify: `infrastructure/service/AnchorService.java`
- Modify: `infrastructure/service/impl/AnchorServiceImpl.java`
- Modify: `infrastructure/persistence/repository/AnchorRepository.java`
- Modify: `infrastructure/persistence/repository/impl/AnchorRepositoryImpl.java`

**Interfaces:**
- `AnchorService.merge(Anchor) -> Anchor`.
- Outbox payload has `snapshotId`, `batchId`, `batchCode`, `merkleRoot`.
- Besu anchor: chainId = private network id; Polygon anchor: chainId = public chain id; both set `snapshot`.
- `checkConfirmations` selects client by `anchor.chainId` and updates both chains.

- [ ] **Step 1: Add `merge`** through service/repository.
- [ ] **Step 2: Parse outbox payload and upsert anchor** per chain (update pending anchor if same snapshot+chain, else create).
- [ ] **Step 3: Fix `checkConfirmations`** to use the right client.
- [ ] **Step 4: Compile.**

---

### Task 7: Public key endpoint, legacy route fix, config

**Files:**
- Create: `modules/ver/rest/QrKeyResource.java`
- Modify: `modules/ver/VerPublicApplication.java`
- Modify: `modules/blockchain/facade/impl/VerificationFacadeImpl.java`
- Modify: `modules/ver/facade/impl/TraceFacadeImpl.java` (scan logging)
- Modify: `src/main/resources/application.properties` (defaults only)
- Create: `ecofarm_backend/README-QR-SIGNING.md` (dev setup/runbook)

**Interfaces:**
- `GET /public/qr/keys` → `{ "keys": [{ "kid", "alg", "publicKey", "status" }] }`.
- `VerificationFacadeImpl` delegates to `TraceFacade`; the legacy fake verify path is no longer reachable.
- `TraceFacade.getTrace` logs scans (count, last scan, suspicious) and sets `scanInfo`.

- [ ] **Step 1: Add key resource + register it.**
- [ ] **Step 2: Switch `VerificationFacadeImpl` to `TraceFacade`.**
- [ ] **Step 3: Port scan logging into `TraceFacadeImpl.getTrace`** using existing thresholds.
- [ ] **Step 4: Add config defaults + README** with key generation, env, and endpoint URLs.
- [ ] **Step 5: Compile.**

---

### Task 8: Flutter dependencies, config, models

**Files:**
- Modify: `pubspec.yaml`
- Create: `lib/core/app_config.dart`, `lib/core/api_client.dart`, `lib/core/app_theme.dart`
- Create: `lib/features/verify/data/models/*.dart`

**Interfaces:**
- `AppConfig.apiBaseUrl` from `--dart-define=API_BASE_URL`, default emulator URL.
- `AppConfig.traceHost`, `embeddedPublicKeys`, `clockSkew`.
- `TraceApi.getTrace(code)`, `TraceApi.verify(code)`, `TraceApi.getPublicKeys()`.
- Models parse backend JSON; tolerate missing legacy fields.

- [ ] **Step 1: Add deps** (`mobile_scanner`, `cryptography`, `dio`, `app_links`) via `flutter pub add`.
- [ ] **Step 2: Add config/client/models.**
- [ ] **Step 3: `flutter analyze`.**

---

### Task 9: Token parser + Ed25519 verifier + tests

**Files:**
- Create: `lib/features/verify/domain/qr_token.dart`
- Create: `lib/features/verify/domain/qr_token_parser.dart`
- Create: `lib/features/verify/domain/qr_signature_verifier.dart`
- Test: `test/qr_token_parser_test.dart`, `test/qr_signature_verifier_test.dart`

**Interfaces:**
- `QrTokenParser.parse(String raw) -> QrParseResult` (`valid`, `legacy`, `invalid` with reason).
- `QrSignatureVerifier.verify(QrToken token) -> Future<SignatureCheck>` (`valid`, `invalid`, `unknownKey`).
- Exact payload bytes; `base64Url.normalize`; code/path match; `iat` skew; debug-only http/localhost.

- [ ] **Step 1: Write failing parser tests** (valid, legacy, bad host, bad code, missing signature, tampered payload).
- [ ] **Step 2: Write failing signature test** with a generated Ed25519 keypair and a fixed payload.
- [ ] **Step 3: Implement parser/verifier; run tests.**
- [ ] **Step 4: Add a cross-language fixture** generated by the backend codec (public key + payload + signature) and verify it in Dart.

---

### Task 10: Verification orchestration + tests

**Files:**
- Create: `lib/features/verify/domain/verification_outcome.dart`
- Create: `lib/features/verify/domain/qr_verification_service.dart`
- Test: `test/verification_outcome_test.dart` (or fold into parser tests)

**Interfaces:**
- `QrVerificationService.verify(String raw) -> Future<VerificationOutcome>`.
- Outcome statuses: `verified`, `legacyUnsigned`, `invalidSignature`, `unknownKey`, `dataMismatch`, `chainMismatch`, `pending`, `unavailable`, `recalled`, `notFound`, `rateLimited`, `networkError`.
- Compare `trace.authenticity.payload == token.payload` and `trace.blockchain.merkleRoot == token.rootHex`.
- `POST verify` only after comparisons; `recalled` overrides.

- [ ] **Step 1: Implement outcome + service** with injectable `TraceApi` and `QrSignatureVerifier` for tests.
- [ ] **Step 2: Add unit tests** for payload mismatch, chain unavailable, recalled priority.
- [ ] **Step 3: `flutter test`.**

---

### Task 11: Flutter UI + deep links + app links config

**Files:**
- Create: `lib/features/verify/presentation/scan_page.dart`
- Create: `lib/features/verify/presentation/result_page.dart`
- Create: `lib/features/verify/presentation/widgets/*.dart`
- Modify: `lib/main.dart`, `lib/app.dart`
- Modify: `android/app/src/main/AndroidManifest.xml`
- Modify: `ios/Runner/Info.plist`
- Create: `ios/Runner/Runner.entitlements` (document Xcode step)

**Interfaces:**
- `ScanPage` uses `MobileScanner`, manual input fallback, torch toggle; navigates to `ResultPage`.
- `ResultPage` renders status color/icon, batch, timeline, blockchain card, explorer link, retry/rescan.
- `App` handles `app_links` initial/stream links; dedupe.

- [ ] **Step 1: Build theme + widgets.**
- [ ] **Step 2: Build scan/result pages; wire service.**
- [ ] **Step 3: Add App Links manifest/entitlements + camera permission.**
- [ ] **Step 4: `flutter analyze` + `flutter test`.**
- [ ] **Step 5: Build debug APK** (`flutter build apk --debug`) or at least `flutter build web` to prove compilation.

---

### Task 12: End-to-end verification

- [ ] **Step 1: Backend tests** `./mvnw -q test`.
- [ ] **Step 2: Flutter** `flutter analyze && flutter test`.
- [ ] **Step 3: Dev run**: backend on `:8080`, app with `API_BASE_URL` pointing at the machine; generate a batch, print labels, scan a real label.
- [ ] **Step 4: Negative tests**: flip a payload byte in a generated QR → app rejects before API; stop backend/RPC → app shows `UNAVAILABLE`; mutate DB event → `MISMATCH`.
- [ ] **Step 5: Update docs** with the actual commands used.

---

## Self-Review Notes

- Spec coverage: signing, key management, DB, trace authenticity, chain verification, legacy labels, Flutter scan/verify/UI, tests, rollout docs are covered.
- Deliberate v1 cuts: label-manifest anchoring, offline Merkle proof, dynamic QR, DB key table; all remain in the spec as phase 2/3.
- The chain verification implementation follows the **actual** anchoring mechanism (tx calldata), not the unused Solidity contract; the contract path remains a fallback.
- No private key is committed; dev keys go to ignored `.env` and the public key into app config.
- Commits are optional and scoped because the parent repo has unrelated staged files.
