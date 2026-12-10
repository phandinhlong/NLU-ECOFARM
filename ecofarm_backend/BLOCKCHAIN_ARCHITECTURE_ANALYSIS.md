# BLOCKCHAIN ARCHITECTURE ANALYSIS - EcoFarm Backend

**Date:** 2026-12-11  
**Analyst:** Senior Blockchain Engineer  
**Scope:** Review current blockchain implementation vs. target architecture (Merkle batching + Polygon anchoring)

---

## 1. TÓM TẮT 5 DÒNG

| Hạng mục | Nội dung |
|----------|----------|
| **Hiện trạng** | Đã có hạ tầng cơ bản: Merkle tree per batch, dual-chain anchoring (Besu private + Polygon Amoy), outbox pattern, verification API. Smart contract chỉ lưu `merkleRoot` theo `batchId`. |
| **Vấn đề lớn nhất** | **Mỗi nhật ký canh tác (CultivationEvent) tạo 1 outbox event → 1 giao dịch Besu + 1 giao dịch Polygon**. Chưa gom batch (Merkle root định kỳ), chưa có hash chain (prevHash) trên Besu, payload JSON không canonical (thứ tự key Map không đảm bảo). |
| **Việc nên làm đầu tiên** | 1) Chuẩn hóa payload (canonical JSON, thêm `prevHash` vào CultivationEvent), 2) Sửa contract Besu chỉ nhận `bytes32`, 3) Viết module Merkle batching + cron job neo root lên Polygon. |
| **Chi phí ước tính** | Cần đo gas thực tế trên Amoy. Với 10.000 bản ghi/ngày: hiện tại ~10k tx/ngày × 50k gas ≈ 500M gas/ngày; mục tiêu 1 tx/ngày ≈ 50k gas/ngày (tiết kiệm 10.000x). |
| **Trạng thái bảo mật** | Private key đọc từ env (`PRIVATE_ACCOUNT_KEY`, `PUBLIC_ACCOUNT_KEY`) — **KHÔNG hard-code trong repo**. Tuy nhiên RPC endpoint Polygon public node (publicnode.com) không bảo mật cho production. |

---

## 2. KẾT QUẢ PHẦN 1: KIỂM TRA HIỆN TRẠNG (CÓ BẰNG CHỨNG)

### a) Smart Contract: Các hàm ghi dữ liệu

**File:** `ecofarm_backend/src/main/java/jakarta/ecofarm_backend/modules/blockchain/contracts/BlockchainAnchoring.sol` (lines 1-41)

```solidity
// SPDX-License-Identifier: MIT
pragma solidity ^0.8.0;

contract BlockchainAnchoring {
    address public owner;
    mapping(bytes32 => bool) public anchoredBatches;
    mapping(bytes32 => bytes32) public merkleRoots;
    event AnchorStored(bytes32 indexed batchId, bytes32 merkleRoot, uint256 timestamp);
    modifier onlyOwner() { require(msg.sender == owner, "Only owner can call this"); _; }
    constructor() { owner = msg.sender; }
    
    // Owner stores a Merkle root for a batch
    function anchorBatch(bytes32 batchId, bytes32 merkleRoot) external onlyOwner {
        require(!anchoredBatches[batchId], "Batch already anchored");
        anchoredBatches[batchId] = true;
        merkleRoots[batchId] = merkleRoot;
        emit AnchorStored(batchId, merkleRoot, block.timestamp);
    }
    
    function isAnchored(bytes32 batchId) external view returns (bool) { return anchoredBatches[batchId]; }
    function getMerkleRoot(bytes32 batchId) external view returns (bytes32) { return merkleRoots[batchId]; }
}
```

**Đánh giá:**
| Thuộc tính | Giá trị | Ghi chú |
|------------|---------|---------|
| Tham số ghi | `bytes32 batchId`, `bytes32 merkleRoot` | ✅ Đã dùng hash (bytes32), không phải chuỗi dài |
| Emit event | ✅ `AnchorStored` | Có `batchId`, `merkleRoot`, `timestamp` |
| Kiểm soát quyền | ✅ `onlyOwner` modifier | Chỉ owner (ví backend) được gọi |
| Chống ghi trùng | ✅ `require(!anchoredBatches[batchId])` | BatchId chỉ neo 1 lần |
| **Thiếu** | Không có `fromSeq`, `toSeq`, `count` | Không biết batch bao nhiêu bản ghi, từ seq nào đến seq nào |
| **Thiếu** | Không hỗ trợ neo lại (re-anchor) | Cần hàm `updateMerkleRoot` cho phép owner cập nhật |

---

### b) Hash: Thuật toán & Chuẩn hóa Payload

| Điểm kiểm tra | Kết quả | Bằng chứng |
|---------------|---------|------------|
| Thuật toán | **keccak256** (Web3j `Hash.sha3String`) | `MerkleTreeServiceImpl.java:25`, `QcServiceImpl.java:165`, `TraceServiceImpl.java:210` |
| Payload chuẩn hóa | **KHÔNG** (dùng `LinkedHashMap` + Jackson `writeValueAsString`) | `QcServiceImpl.java:686-713`, `BlockchainPayloadUtil.java:25-30` |
| Thứ tự trường cố định | **LinkedHashMap** giữ thứ tự insert | Nhưng phụ thuộc code insert order, không deterministic spec |
| Salt/nonce chống trùng | **Có `saltEnc`** trên Batch | `Batch.java:58`, `MerkleTreeServiceImpl.java:20` |
| prevHash (hash chain) | **KHÔNG CÓ** | `CultivationEvent.java` không có trường `prevHash` |

**Vấn đề:** `ObjectMapper.writeValueAsString(Map)` không đảm bảo canonical JSON (RFC 8785). Jackson serialize Map theo thứ tự insert, nhưng nếu code thay đổi thứ tự put → hash khác. Cần JSON canonicalization hoặc sort keys.

---

### c) "Nối chuỗi" (Hash Chain / prevHash)

| Entity | Có prevHash? | Nơi lưu |
|--------|--------------|---------|
| `CultivationEvent` | **KHÔNG** | `cultivation_events` table không có cột `prev_hash` |
| `LedgerRecord` | **KHÔNG** | Chỉ lưu `tx_hash`, `block_number`, `status` |
| `MerkleSnapshot` | **KHÔNG** | Chỉ lưu `merkle_root`, `leaf_count`, `batch_id` |
| Smart contract Besu | **KHÔNG** | Contract chỉ lưu `merkleRoots[batchId]` |

**Kết luận:** Chưa triển khai hash chain (mỗi bản ghi chứa hash bản ghi trước). Hiện tại chỉ có Merkle tree gom toàn bộ sự kiện của 1 batch.

---

### d) Cấu hình Besu & Polygon (RPC, ChainId, Contract Address)

**File:** `ecofarm_backend/src/main/java/jakarta/ecofarm_backend/config/BlockchainConfig.java` (lines 1-61)

```java
private String privateRpcEndpoint = "http://localhost:8545";
private String privateNetworkId = "1337";
private String privateAccountKey = EnvConfig.getKey("PRIVATE_ACCOUNT_KEY");
private Long privateGasPrice = 1_000_000_000L;  // 1 Gwei

private String publicRpcEndpoint = EnvConfig.getKey("PUBLIC_RPC_ENDPOINT", "https://polygon-amoy-bor-rpc.publicnode.com");
private Integer publicChainId = EnvConfig.getInt("PUBLIC_CHAIN_ID", 80002);
private Long gasPrice = 30_000_000_000L;  // 30 Gwei
private Integer requiredConfirmations = 12;
private String publicAccountKey = EnvConfig.getKey("PUBLIC_ACCOUNT_KEY");
private String publicExplorerUrl = "https://amoy.polygonscan.com/tx/";
```

**File:** `ecofarm_backend/src/main/java/jakarta/ecofarm_backend/infrastructure/blockchain/BesuClient.java:64-84`, `PolygonClient.java:63-87`

| Chain | RPC | ChainId | Account Key | Gas Price | Ghi chú |
|-------|-----|---------|-------------|-----------|---------|
| Besu (private) | `http://localhost:8545` | 1337 | `PRIVATE_ACCOUNT_KEY` | 1 Gwei | Local dev, gas gần như 0 |
| Polygon Amoy | `https://polygon-amoy-bor-rpc.publicnode.com` | 80002 | `PUBLIC_ACCOUNT_KEY` | 30 Gwei (fallback) | **Public node không SLA**, fetchGasPrice từ RPC |

**Cách ghi hiện tại:** `BlockchainAnchoringServiceImpl.java:111-124`
- Mỗi outbox event → **gọi `besuClient.sendTransaction(eventData)` VÀ `polygonClient.sendTransaction(eventData)`**
- Cùng 1 payload JSON (chứa `merkleRoot`, `batchCode`, ...) gửi lên **CẢ 2 chain cùng lúc**
- **Không gom batch**, **không Merkle root định kỳ** — mỗi sự kiện tạo 1 tx Polygon

---

### e) Ví ký giao dịch & Quản lý khóa

| Thành phần | Chi tiết | File/Line |
|------------|----------|-----------|
| Loại ví | Single backend wallet (EOA) | `BesuClient.java:164`, `PolygonClient.java:167` |
| Private key storage | Environment variable qua `EnvConfig.getKey()` | `BlockchainConfig.java:12,24` |
| Hard-code key trong repo? | **KHÔNG** | Đã kiểm tra — chỉ đọc từ env |
| Key rotation | **KHÔNG CÓ** | Chỉ 1 key cho Besu, 1 key cho Polygon |
| Account abstraction / Multisig | **KHÔNG** | EOA đơn giản |
| Vault / KMS | **KHÔNG** | Chỉ env var |

**Cảnh báo:** RPC Polygon dùng public node (`publicnode.com`) — **KHÔNG dùng cho production**. Cần Infura/Alchemy/QuickNode có API key.

---

### f) Database Schema: Bảng nhật ký & Trạng thái ghi chain

**Entity chính:** `CultivationEvent.java` (lines 29-44, 85-86)

```java
@Column(name = "seq") private Integer seq;
@Column(name = "payload", columnDefinition = "TEXT") private String payload;
@Column(name = "event_hash") private String eventHash;
@Enumerated(EnumType.STRING) @Column(name = "status") private EventChainStatus status;
@Column(name = "client_event_id", unique = true) private String clientEventId;
```

**Bảng liên quan blockchain:**
| Bảng | Cột quan trọng | Mục đích |
|------|----------------|----------|
| `cultivation_events` | `event_hash`, `status` (PENDING/CONFIRMED/SUPERSEDED), `seq`, `client_event_id` | Nhật ký canh tác + hash chain status |
| `merkle_snapshots` | `merkle_root`, `leaf_count`, `batch_id` | Snapshot Merkle tree per batch |
| `anchors` | `chain_id`, `contract_address`, `tx_hash`, `block_number`, `confirmations`, `status`, `anchored_at`, `explorer_url` | Anchor record per chain |
| `outbox_events` | `batch_id_hash`, `seq`, `eventdata`, `status` (PENDING/PROCESSING/SUCCESS/FAILED), `attempts`, `target_chain` | Outbox pattern cho anchoring |
| `ledger_records` | `event_id`, `tx_hash`, `block_number`, `status`, `confirmed_at` | Ledger per event (chưa dùng prevHash) |

**Thiếu:** Cột `prev_hash` trên `cultivation_events` để xây hash chain.

---

### g) Độ tin cậy: Retry, Idempotency, Đồng bộ lại

**File:** `BlockchainAnchoringServiceImpl.java:73-159`, `BlockchainAnchoringServiceImpl.java:246-277`

| Cơ chế | Triển khai? | Chi tiết |
|--------|-------------|----------|
| Outbox pattern | ✅ | `OutboxEvent` table + `@Schedule(second="*/10") processOutbox()` |
| Idempotency key | ✅ | Unique constraint `(batch_id_hash, seq)` trên `outbox_events` (line 13) |
| Retry logic | ✅ | `attempts` counter, max 5 lần → DLQ (Dead Letter Queue) |
| Rate limiting | ✅ | `Semaphore(2)` giới hạn 2 tx đồng thời |
| Confirmation polling | ✅ | `@Schedule(second="0/5") checkConfirmations()` poll 12 confirmations |
| Xử lý thất bại Besu | ⚠️ | Nếu Besu fail → mark outbox FAILED, **Polygon vẫn được thử** (line 116-127) |
| Xử lý thất bại Polygon | ⚠️ | Polygon fail chỉ log warning (non-fatal), **không retry riêng** |
| Đồng bộ lại mất RPC | ❌ | Chỉ poll confirmations cho anchor PENDING, **không rescan block** |

**Vấn đề:** Polygon fail không được retry độc lập — nếu Besu thành công, Polygon fail thì outbox vẫn complete, anchor Polygon không được tạo lại.

---

### h) Dữ liệu nhạy cảm trong payload/hash/chain

**Payload QC event (ví dụ):** `QcServiceImpl.java:684-714`

```java
payloadMap.put("schemaVersion", "1.0");
payloadMap.put("eventType", "QC");
payloadMap.put("batchCode", ...);
payloadMap.put("occurredAt", ...);
payloadMap.put("actorRef", "usr_" + actorId);  // <-- PII: user reference
dataMap.put("brixSamples", ...);               // <-- Dữ liệu kỹ thuật
dataMap.put("weightSamples", ...);
dataMap.put("avgBrix", ...);
dataMap.put("avgWeightKg", ...);
dataMap.put("passed", ...);
dataMap.put("failureReason", ...);
dataMap.put("note", ...);                      // <-- Có thể chứa ghi chú nhạy cảm
payloadMap.put("attachments", photoHashes);    // <-- Hash ảnh (không phải dữ liệu thô)
```

**Đánh giá:**
- ✅ **Không** lưu giá bán, số điện thoại, tên người dùng trực tiếp
- ⚠️ `actorRef` = `"usr_" + userId` — pseudo-anonymous nhưng có thể link ngược
- ⚠️ `note` field do người dùng nhập — **có rủi ro leak PII** nếu farmer ghi ghi chú cá nhân
- ✅ Ảnh chỉ lưu hash (SHA-256), không lên chain
- ✅ Payload chỉ chứa hash (`eventHash = keccak256(payloadJson)`), dữ liệu thô **KHÔNG** lên chain

---

### i) Merkle Tree, Batching, Cron Job hiện có

**Merkle Tree:** `MerkleTreeServiceImpl.java:17-51`
- Input: `List<CultivationEvent>` của 1 batch, có `saltEnc`
- Leaf: `keccak256(salt + ":" + seq + ":" + eventHash)`
- Combine: `keccak256(left + right)` — **KHÔNG dùng OpenZeppelin MerkleProof** (sắp xếp cặp, padding)
- Output: `MerkleResult(merkleRoot, leafHashes, leavesJson)`

**Batching:** **KHÔNG CÓ** cron job gom batch định kỳ
- Hiện tại: Mỗi `CultivationEvent` tạo → `OutboxEvent` → anchor ngay lập tức
- `MerkleSnapshot` chỉ tạo khi batch chuyển sang `ANCHORING` status (chưa thấy code tạo snapshot tự động)

**Cron jobs hiện có:**
| Job | Schedule | Chức năng |
|-----|----------|-----------|
| `processOutbox()` | `@Schedule(second="*/10")` | Xử lý outbox, gửi tx Besu + Polygon |
| `checkConfirmations()` | `@Schedule(second="0/5")` | Poll confirmations, cập nhật status anchor |

---

### j) Xác minh công khai hiện tại (QR, Explorer, API)

**API Verification:** `TraceServiceImpl.java:198-377` (`verify()` method)

**Luồng xác minh:**
1. User scan QR → frontend gọi `GET /api/verify/{code}`
2. Backend load `TraceView` từ `VerTraceRepository` (native query)
3. Kiểm tra chữ ký QR (Ed25519, kid-based key rotation)
4. Tính lại Merkle root từ `CultivationEvent` entities trong DB
5. So sánh: `storedRoot` (DB) vs `computedRoot` (tính lại) vs `onChainRoot` (đọc từ tx input hoặc contract call)
6. Kiểm tra confirmations ≥ 12
7. Trả `VerifyResultView` với status: `MATCH` / `MISMATCH` / `PENDING` / `UNAVAILABLE` / `RECALLED` / `EXPIRED` / `STALE` / `SIGNATURE_INVALID` / `UNKNOWN_KEY`

**Proof Bundle API:** `BlockchainServiceImpl.java:294-368` (`getProofBundle()`)
- Trả `ProofBundleView`: `batchCode`, `batchIdHash`, `hashAlgorithm="keccak256"`, `canonicalization="RFC8785"`, `salt`, `merkleRoot`, `leaves[]` (index, eventHash, leafHash, **proof=null**), `events[]`, `anchorResponse`

**Thiếu:** `proof` trong `LeafView` là `null` — **chưa trả Merkle proof** cho từng leaf để user tự verify offline.

**Explorer link:** Tự build từ config: `https://amoy.polygonscan.com/tx/{txHash}`

---

## 3. BẢNG SO SÁNH PHẦN 2: HIỆN TRẠNG vs KIẾN TRÚC ĐÍCH

| # | Hạng mục | Hiện trạng | Kiến trúc đích | Khoảng cách | Mức ưu tiên |
|---|----------|------------|----------------|-------------|-------------|
| 1 | **Lưu off-chain** | ✅ Payload JSON lưu DB (`cultivation_events.payload`), chỉ hash lên chain | ✅ Giữ nguyên | **Đạt** | - |
| 2 | **Ghi hash thay vì dữ liệu thô** | ✅ `eventHash = keccak256(payload)` | ✅ Giữ nguyên | **Đạt** | - |
| 3 | **Hash chain trên Besu (prevHash)** | ❌ **KHÔNG CÓ** `prevHash` trên `CultivationEvent` | ✅ Mỗi event chứa `prevHash` của event trước, tạo chuỗi bất biến | **Thiếu** | **Cao** |
| 4 | **Merkle batching (gom hàng ngày/tuần)** | ❌ Mỗi event = 1 tx Besu + 1 tx Polygon | ✅ Gom N events → 1 Merkle root → 1 tx Polygon/ngày | **Thiếu** | **Cao** |
| 5 | **Neo root lên Polygon (anchorRoot)** | ❌ Gửi payload JSON toàn bộ lên Polygon (gas tốn) | ✅ Contract `anchorRoot(bytes32 root, uint64 fromSeq, uint64 toSeq, uint32 count)` | **Sai** (gửi dữ liệu thô JSON) | **Cao** |
| 6 | **Lưu Merkle proof per leaf** | ❌ `LeafView.proof = null` | ✅ Lưu `proof[]` (sibling hashes + path) cho từng leaf | **Thiếu** | **Trung** |
| 7 | **API xác minh công khai** | ✅ Có `verify()`, `getProofBundle()` | ✅ Mở rộng: trả thêm `proof`, `leafIndex`, `batchRange` | **Thiếu một phần** | **Trung** |
| 8 | **Quản lý khóa (Key management)** | ⚠️ Single EOA, env var, public RPC node | ✅ Vault/KMS, key rotation, multisig, dedicated RPC | **Thiếu** | **Trung** |
| 9 | **Xử lý lỗi / Retry / Idempotency** | ⚠️ Có outbox + retry Besu, **Polygon fail không retry độc lập** | ✅ Retry độc lập per chain, DLQ per chain, rescan block | **Thiếu một phần** | **Trung** |
| 10 | **Bảo vệ dữ liệu nhạy cảm** | ⚠️ `actorRef`, `note` có thể leak PII | ✅ Redact PII trước khi hash, chỉ hash dữ liệu kỹ thuật | **Thiếu một phần** | **Thấp** |
| 11 | **Canonical JSON (RFC 8785)** | ❌ Jackson `LinkedHashMap` không deterministic | ✅ Sort keys + RFC 8785 hoặc fixed schema (Protobuf/JSON Schema) | **Thiếu** | **Cao** |
| 12 | **Contract hỗ trợ re-anchor / batch range** | ❌ Chỉ `anchorBatch(batchId, root)`, không update | ✅ `updateMerkleRoot`, `anchorRange(fromSeq, toSeq, root)` | **Thiếu** | **Cao** |

---

## 4. KẾ HOẠCH CHUYỂN ĐỔI PHẦN 3 (CHƯA THỰC HIỆN)

### Giai đoạn 1: Chuẩn hóa Payload & Hash Chain (Foundation)
**Mục tiêu:** Canonical JSON, thêm `prevHash` vào `CultivationEvent`, sửa Merkle tree dùng prevHash.

| Việc cần làm | File/Module bị ảnh hưởng | Cách kiểm thử | Rủi ro | Công sức |
|-------------|-------------------------|---------------|--------|----------|
| 1.1 Thêm cột `prev_hash VARCHAR(66)` vào `cultivation_events` (Liquibase) | `db/changes/XXX-add-prev-hash.sql`, `CultivationEvent.java` | Migration test, existing data `prev_hash=NULL` | Thấp | 0.5 ngày |
| 1.2 Sửa `CultivationEventService.save()`: tự động set `prevHash = lastEvent.eventHash` | `CultivationEventServiceImpl.java`, `CultivationEventRepository` | Unit test: seq=1 → prevHash=null, seq>1 → prevHash=prev.eventHash | Thấp | 0.5 ngày |
| 1.3 Canonical JSON: thay `ObjectMapper.writeValueAsString(Map)` bằng **sorted keys** hoặc **JSON Schema/Protobuf** | `QcServiceImpl.java:731`, `BlockchainPayloadUtil.java`, all event builders | Golden file test: same input → same hash across runs | **Cao** (breaking change hash) | 1 ngày |
| 1.4 Cập nhật `MerkleTreeServiceImpl`: leaf = `keccak256(salt:seq:eventHash:prevHash)` | `MerkleTreeServiceImpl.java:22-25` | Test vector so sánh với reference implementation | Trung | 0.5 ngày |
| 1.5 Thêm integration test: tạo 3 events → verify hash chain integrity | `CultivationEventServiceImplTest.java` | CI pass | Thấp | 0.5 ngày |

**Tổng giai đoạn 1:** ~3 ngày

---

### Giai đoạn 2: Sửa Smart Contract Besu (Chỉ nhận bytes32)
**Mục tiêu:** Contract Besu chỉ lưu `bytes32` (hash), không nhận JSON payload.

| Việc cần làm | File/Module bị ảnh hưởng | Cách kiểm thử | Rủi ro | Công sức |
|-------------|-------------------------|---------------|--------|----------|
| 2.1 Viết contract mới `EventLogAnchor.sol`: `appendHash(bytes32 eventHash, bytes32 prevHash)`, `getHashChainRoot()` | `modules/blockchain/contracts/EventLogAnchor.sol` (mới) | Unit test Foundry/Hardhat: append 100 hashes, verify root | Trung | 1 ngày |
| 2.2 Deploy Besu testnet, cập nhật `BlockchainConfig`: `privateContractAddress` | `BlockchainConfig.java`, `BesuClient.java` | Integration test: send hash, read back | Thấp | 0.5 ngày |
| 2.3 Sửa `BesuClient.sendTransaction()`: encode call `appendHash(eventHash, prevHash)` thay vì gửi raw JSON | `BesuClient.java:64-84`, `BlockchainAnchoringServiceImpl.java:111` | Test: tx input là ABI-encoded call, không phải JSON | Trung | 0.5 ngày |
| 2.4 Migration: đọc hash chain từ DB, rebuild on-chain (one-time) | Script migration | Verify on-chain root = off-chain root | Cao (one-time) | 1 ngày |

**Tổng giai đoạn 2:** ~3 ngày

---

### Giai đoạn 3: Module Merkle Batching (Core)
**Mục tiêu:** Gom N events chưa neo → Merkle tree → 1 root → anchor Polygon định kỳ.

| Việc cần làm | File/Module bị ảnh hưởng | Cách kiểm thử | Rủi ro | Công sức |
|-------------|-------------------------|---------------|--------|----------|
| 3.1 Viết `MerkleBatchingService`: `buildBatch(List<CultivationEvent> pending)` → `BatchResult(root, fromSeq, toSeq, count, leaves[], proofs[])` | `infrastructure/service/MerkleBatchingService.java` (mới), `MerkleTreeServiceImpl` | Unit test: 1/2/3/10/100 events, verify root = rebuild from leaves | Trung | 1.5 ngày |
| 3.2 Viết contract Polygon `MerkleAnchor.sol`: `anchorRoot(bytes32 root, uint64 fromSeq, uint64 toSeq, uint32 count)`, `updateRoot()`, events | `modules/blockchain/contracts/MerkleAnchor.sol` (mới) | Foundry test: anchor, update, query, verify proof | Trung | 1 ngày |
| 3.3 Cron job `DailyAnchorJob`: `@Schedule(cron="0 2 * * *")` gom events `status=CONFIRMED` AND `anchored=false` → build batch → send Polygon tx → mark events `anchored=true` + lưu `batchId`, `txHash`, `proof` | `BlockchainAnchoringServiceImpl.java` (refactor), new `DailyAnchorJob.java` | Integration test: 50 events → 1 tx Polygon, verify all 50 proofs | **Cao** | 2 ngày |
| 3.4 Idempotency: `OutboxEvent.target_chain` tách `BESU` / `POLYGON` / `BOTH`, retry riêng biệt | `OutboxEvent.java:46`, `BlockchainAnchoringServiceImpl.java:106-127` | Test: Polygon fail → retry Polygon only, Besu unaffected | Trung | 1 ngày |
| 3.5 Lưu `merkle_proof` (JSON array sibling hashes) vào `cultivation_events` hoặc bảng mới `merkle_proofs` | Liquibase, `CultivationEvent.java`, `MerkleBatchingService` | Test: verify proof off-chain matches on-chain root | Trung | 1 ngày |

**Tổng giai đoạn 3:** ~6.5 ngày

---

### Giai đoạn 4: Contract Neo Polygon & Access Control
**Mục tiêu:** Contract production-ready trên Polygon.

| Việc cần làm | File/Module bị ảnh hưởng | Cách kiểm thử | Rủi ro | Công sức |
|-------------|-------------------------|---------------|--------|----------|
| 4.1 Finalize `MerkleAnchor.sol`: `onlyOwner`, `anchorRoot`, `updateRoot`, `getRoot(batchId)`, `getBatchRange(batchId)`, events `RootAnchored`, `RootUpdated` | `modules/blockchain/contracts/MerkleAnchor.sol` | Full test coverage: anchor, update, query, pause, emergency withdraw | Trung | 1 ngày |
| 4.2 Deploy Polygon Amoy testnet, verify contract, update `BlockchainConfig.publicContractAddress` | Script deploy, `BlockchainConfig.java` | Integration test: anchor → verify on Polygonscan | Thấp | 0.5 ngày |
| 4.3 Cập nhật `PolygonClient.sendTransaction()`: encode `anchorRoot(root, fromSeq, toSeq, count)` | `PolygonClient.java`, `DailyAnchorJob` | Test: tx input decode đúng trên Polygonscan | Trung | 0.5 ngày |
| 4.4 Gas estimation: đo `gasUsed` thực tế cho 1 anchor (amoy) | Script + `PolygonClient.getTransactionInfo()` | Log gasUsed, tính cost | Thấp | 0.5 ngày |

**Tổng giai đoạn 4:** ~2.5 ngày

---

### Giai đoạn 5: API Xác Minh Công Khai + Merkle Proof
**Mục tiêu:** User tự verify offline bằng proof từ API.

| Việc cần làm | File/Module bị ảnh hưởng | Cách kiểm thử | Rủi ro | Công sức |
|-------------|-------------------------|---------------|--------|----------|
| 5.1 Sửa `ProofBundleView.LeafView`: thêm `proof: List<String>`, `leafIndex: int` | `infrastructure/service/ProofBundleView.java`, `BlockchainServiceImpl.java:294-368` | Test: API trả proof cho từng leaf | Thấp | 0.5 ngày |
| 5.2 `MerkleBatchingService.buildProof(leafIndex, leaves[])`: trả sibling path | `MerkleBatchingService.java` | Unit test: verify proof với root = on-chain root | Trung | 0.5 ngày |
| 5.3 Frontend "Xác minh trên blockchain" page: nhập mã QR → hiển thị timeline + proof + link Polygonscan + nút "Tự verify" (JS verify) | Frontend (ngoài scope backend) | E2E test: scan QR → verify thành công | Thấp | (Frontend) |
| 5.4 Cập nhật `TraceService.verify()`: kiểm tra proof nếu client cung cấp | `TraceServiceImpl.java:198-377` | Test: verify với proof vs không proof | Thấp | 0.5 ngày |

**Tổng giai đoạn 5:** ~2 ngày (backend only)

---

### Giai đoạn 6: Testnet → Mainnet & Monitoring
**Mục tiêu:** Production readiness.

| Việc cần làm | File/Module bị ảnh hưởng | Cách kiểm thử | Rủi ro | Công sức |
|-------------|-------------------------|---------------|--------|----------|
| 6.1 Testnet Amoy full flow: 1000 events/ngày × 7 ngày | Staging env | Monitor gas, confirmations, error rate | Trung | 3 ngày |
| 6.2 Gas optimization: `gasLimit` tuning, `EIP-1559` maxFeePerGas | `PolygonClient.java:72`, `fetchGasPrice()` | Benchmark gasUsed vs baseline | Thấp | 1 ngày |
| 6.3 Monitoring/Alerting: failed anchor alert, confirmation delay, RPC health | `BlockchainAnchoringServiceImpl`, new `BlockchainHealthCheck` | Alert test | Thấp | 1 ngày |
| 6.4 Mainnet deploy: multisig owner, timelock, emergency pause | Contract deploy script | Security review | **Cao** | 2 ngày |
| 6.5 Documentation: API spec, verify guide, disaster recovery | `docs/blockchain/` | Review | Thấp | 1 ngày |

**Tổng giai đoạn 6:** ~8 ngày

---

### TỔNG CỘNG ƯỚC TÍNH: ~25 NGÀY (5 tuần)

---

## 5. ƯỚC TÍNH CHI PHÍ PHẦN 4

### Giả định
| Tham số | Giá trị | Nguồn |
|---------|---------|-------|
| Gas price Polygon Amoy | **30 Gwei** (30×10⁹ wei) | `BlockchainConfig.java:20` (fallback) |
| Gas price Polygon Mainnet | **30-50 Gwei** (thực tế 2026) | Cần kiểm tra thực tế |
| POL price | **$0.50 / POL** (giả định 2026) | Cần kiểm tra CoinGecko lúc triển khai |
| Gas limit per tx (anchor) | **~100,000** (hiện tại) | `BesuClient.java:70`, `PolygonClient.java:72` |
| Gas used thực tế (anchor) | **~50,000** (ước tính) | **CẦN ĐO TRÊN AMOY** |

### So sánh mô hình

| Mức độ | Bản ghi/ngày | Mô hình A: Mỗi bản ghi 1 tx Polygon | Mô hình B: 1 Merkle root/ngày |
|--------|--------------|--------------------------------------|-------------------------------|
| **Thấp** | 100 | 100 tx × 50k gas = **5M gas/ngày** | 1 tx × 50k gas = **50k gas/ngày** |
| **Trung bình** | 1,000 | 1,000 tx × 50k gas = **50M gas/ngày** | 1 tx × 50k gas = **50k gas/ngày** |
| **Cao** | 10,000 | 10,000 tx × 50k gas = **500M gas/ngày** | 1 tx × 50k gas = **50k gas/ngày** |

### Chi phí POL/ngày (giả định 30 Gwei, $0.50/POL)

| Mức độ | Mô hình A (POL/ngày) | Mô hình B (POL/ngày) | Tiết kiệm |
|--------|---------------------|---------------------|-----------|
| 100 | 5M × 30e9 wei = 0.15 POL ≈ **$0.075** | 50k × 30e9 = 0.0015 POL ≈ **$0.00075** | **100x** |
| 1,000 | 50M → 1.5 POL ≈ **$0.75** | 50k → 0.0015 POL ≈ **$0.00075** | **1,000x** |
| 10,000 | 500M → 15 POL ≈ **$7.50** | 50k → 0.0015 POL ≈ **$0.00075** | **10,000x** |

### Chi phí POL/tháng (30 ngày)

| Mức độ | Mô hình A | Mô hình B |
|--------|-----------|-----------|
| 100 | $2.25 | $0.0225 |
| 1,000 | $22.50 | $0.0225 |
| 10,000 | **$225.00** | **$0.0225** |

> ⚠️ **Lưu ý quan trọng:** Gas used thực tế **CHƯA ĐƯỢC ĐO** trên Amoy. Cần chạy script đo `gasUsed` cho `anchorRoot()` call trước khi chốt số liệu. Giá POL và gas price biến động — phải check realtime khi triển khai mainnet.

---

## 6. DANH SÁCH CÂU HỎI CẦN TRẢ LỜI TRƯỚC KHI BẮT ĐẦU SỬA

| # | Câu hỏi | Lý do cần biết |
|---|---------|----------------|
| 1 | **Contract Besu hiện tại đã deploy chưa? Địa chỉ là gì?** | Cần biết để migration hash chain lên on-chain (Giai đoạn 2.4) |
| 2 | **Contract Polygon (BlockchainAnchoring) đã deploy trên Amoy chưa? Địa chỉ?** | Cần địa chỉ để config `publicContractAddress` |
| 3 | **Có yêu cầu giữ lịch sử hash chain trên Besu vĩnh viễn không?** | Ảnh hưởng thiết kế contract (append-only vs prunable) |
| 4 | **Tần suất batch mong muốn: ngày 1 lần (02:00) hay tuần 1 lần?** | Xác định cron schedule Giai đoạn 3.3 |
| 5 | **Batch size tối đa cho 1 root Polygon? (gas limit ~30M Polygon)** | Tính `maxEventsPerBatch` — nếu event lớn thì Merkle tree depth tăng gas verify |
| 6 | **Frontend team sẵn sàng tích hợp "Verify proof" client-side (JS)?** | Giai đoạn 5.3 cần coordination |
| 7 | **Có budget cho RPC provider production (Infura/Alchemy/QuickNode)?** | Public node `publicnode.com` không dùng được production |
| 8 | **Key management: có Vault/AWS KMS/Azure Key Vault sẵn không?** | Giai đoạn 8 (key rotation, multisig) |
| 9 | **Có yêu cầu compliance (GDPR) xóa dữ liệu off-chain? Hash chain immutable?** | Nếu cần "right to be forgotten" → hash chain design phức tạp hơn |
| 10 | **Testnet Amoy có sẵn POL testnet không? Hoặc cần faucet?** | Cho Giai đoạn 6.1 testing |

---

## PHỤ LỤC: DANH SÁCH FILE CHÍNH LIÊN QUAN

| File | Mô tả |
|------|-------|
| `modules/blockchain/contracts/BlockchainAnchoring.sol` | Contract Polygon hiện tại |
| `infrastructure/blockchain/BesuClient.java` | Besu RPC client |
| `infrastructure/blockchain/PolygonClient.java` | Polygon RPC client |
| `config/BlockchainConfig.java` | Cấu hình chain, keys, RPC |
| `infrastructure/service/impl/BlockchainAnchoringServiceImpl.java` | Outbox processor + dual-chain anchor |
| `infrastructure/service/impl/BlockchainServiceImpl.java` | Anchor API, proof bundle, verify |
| `infrastructure/service/impl/MerkleTreeServiceImpl.java` | Merkle tree build (keccak256) |
| `infrastructure/service/impl/TraceServiceImpl.java` | Verification API |
| `infrastructure/persistence/entity/CultivationEvent.java` | Nhật ký canh tác entity |
| `infrastructure/persistence/entity/MerkleSnapshot.java` | Merkle snapshot entity |
| `infrastructure/persistence/entity/Anchor.java` | Anchor record entity |
| `infrastructure/persistence/entity/OutboxEvent.java` | Outbox event entity |
| `common/util/BlockchainPayloadUtil.java` | Extract root from tx input |
| `db/changes/006-event-log-schema.sql` | Schema cultivation_events |
| `db/changes/000-full-seed-data.sql` | Seed data bao gồm anchors, snapshots |

---

**KẾT LUẬN:** Dự án đã có nền tảng tốt (Merkle tree, dual-chain, outbox, verification API) nhưng **chưa triển khai Merkle batching** — nguyên nhân chính tốn gas Polygon. Ưu tiên cao nhất: **Giai đoạn 1 (canonical JSON + prevHash) → Giai đoạn 3 (batching + cron job)**. Cần duyệt kế hoạch trước khi bắt đầu code.

---
**Người phân tích:** Senior Blockchain Engineer  
**Ngày:** 2026-12-11  
**Trạng thái:** Chờ duyệt kế hoạch