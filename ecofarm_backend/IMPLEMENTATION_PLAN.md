# IMPLEMENTATION PLAN - Blockchain Architecture Refactor

**Based on:** BLOCKCHAIN_ARCHITECTURE_ANALYSIS.md + User decisions
**Target:** Merkle batching daily + Polygon anchorRoot + Besu hash chain

---

## PHASE OVERVIEW

| Phase | Name | Duration | Agents |
|-------|------|----------|--------|
| 1 | Foundation: Canonical JSON + prevHash | 3 days | 1 research + 2 coder |
| 2 | Besu Contract: EventLogAnchor.sol | 3 days | 1 research + 1 coder |
| 3 | Merkle Batching Core | 6.5 days | 1 research + 3 coder |
| 4 | Polygon Contract: MerkleAnchor.sol | 2.5 days | 1 research + 1 coder |
| 5 | API Proof + Verify | 2 days | 1 coder |
| 6 | Testnet → Mainnet | 8 days | 1 research + 2 coder |

**Total: ~25 days**

---

## PHASE 1: FOUNDATION (3 days)
**Goal:** Canonical JSON, prevHash column, Merkle leaf = keccak256(salt:seq:eventHash:prevHash)

### Research Tasks (worker-research)
- [ ] R1.1: Find all places where `ObjectMapper.writeValueAsString(Map)` creates event payload → list files + line numbers
- [ ] R1.2: Define canonical JSON spec (RFC 8785 or sorted keys) + test vectors
- [ ] R1.3: Design Liquibase migration for `prev_hash` column on `cultivation_events`

### Coder Tasks (worker-coder) - Can run in parallel after research
- [ ] C1.1: Add `prev_hash` column via Liquibase + update `CultivationEvent.java` entity
- [ ] C1.2: Implement `CanonicalJsonUtil` (sorted keys, RFC 8785 compatible) → replace all `toJson(Map)` calls
- [ ] C1.3: Update `CultivationEventServiceImpl.save()` to auto-set `prevHash = lastEvent.eventHash`
- [ ] C1.4: Update `MerkleTreeServiceImpl.buildTree()` leaf = `keccak256(salt:seq:eventHash:prevHash)`
- [ ] C1.5: Add unit tests: hash chain integrity, canonical JSON deterministic output

### Files to Modify
| File | Change |
|------|--------|
| `db/changes/XXX-add-prev-hash.sql` | NEW: Liquibase migration |
| `infrastructure/persistence/entity/CultivationEvent.java` | Add `prevHash` field |
| `common/util/CanonicalJsonUtil.java` | NEW: Canonical JSON utility |
| `infrastructure/service/impl/QcServiceImpl.java` | Replace `toJson()` with canonical |
| `infrastructure/service/impl/CultivationEventServiceImpl.java` | Set prevHash on save |
| `infrastructure/service/impl/MerkleTreeServiceImpl.java` | Update leaf calculation |
| `infrastructure/service/impl/*ServiceImpl.java` | Any other event creators |

---

## PHASE 2: BESU CONTRACT (3 days)
**Goal:** Deploy `EventLogAnchor.sol` (append-only hash chain) on Besu private

### Research Tasks (worker-research)
- [ ] R2.1: Write `EventLogAnchor.sol` with `appendHash(bytes32 eventHash, bytes32 prevHash)`, `getChainRoot()`, `getHashAt(uint256 index)`
- [ ] R2.2: Write Foundry test suite: append 1000 hashes, verify chain root matches off-chain computation
- [ ] R2.3: Document deployment script for Besu (private network)

### Coder Tasks (worker-coder)
- [ ] C2.1: Add contract to `modules/blockchain/contracts/EventLogAnchor.sol`
- [ ] C2.2: Update `BesuClient.sendTransaction()` to encode `appendHash()` call instead of raw JSON
- [ ] C2.3: Update `BlockchainAnchoringServiceImpl.processSingleEvent()` to send individual event hashes to Besu
- [ ] C2.4: Add config `privateContractAddress` to `BlockchainConfig.java`
- [ ] C2.5: Integration test: create 5 events → verify on-chain chain root = off-chain root

### Files to Modify
| File | Change |
|------|--------|
| `modules/blockchain/contracts/EventLogAnchor.sol` | NEW: Besu hash chain contract |
| `infrastructure/blockchain/BesuClient.java` | Encode appendHash call |
| `infrastructure/service/impl/BlockchainAnchoringServiceImpl.java` | Send per-event to Besu |
| `config/BlockchainConfig.java` | Add privateContractAddress |
| `test/.../BesuContractIntegrationTest.java` | NEW: Integration test |

---

## PHASE 3: MERKLE BATCHING CORE (6.5 days) — **CRITICAL PATH**
**Goal:** Daily cron gom events → 1 Merkle root → 1 Polygon tx

### Research Tasks (worker-research)
- [ ] R3.1: Design `MerkleBatchingService` interface + `BatchResult` record (root, fromSeq, toSeq, count, leaves[], proofs[])
- [ ] R3.2: Write `MerkleAnchor.sol` (Polygon): `anchorRoot(bytes32 root, uint64 fromSeq, uint64 toSeq, uint32 count)`, `updateRoot()`, events `RootAnchored`, `RootUpdated`
- [ ] R3.3: Design OutboxEvent target_chain split: `BESU` | `POLYGON` | `BOTH` + independent retry
- [ ] R3.4: Design proof format: `List<String> siblingHashes` (OpenZeppelin MerkleProof compatible)

### Coder Tasks (worker-coder) - 3 parallel streams
**Stream A: Merkle Batching Service**
- [ ] C3A.1: Implement `MerkleBatchingServiceImpl.buildBatch(pendingEvents)` → `BatchResult`
- [ ] C3A.2: Implement `MerkleBatchingServiceImpl.buildProof(leafIndex, leaves[])` → `List<String>`
- [ ] C3A.3: Unit tests: 1/2/3/10/100/1000 events, verify root = rebuild, verify all proofs

**Stream B: Polygon Contract + Client**
- [ ] C3B.1: Add `MerkleAnchor.sol` to contracts
- [ ] C3B.2: Update `PolygonClient.sendTransaction()` to encode `anchorRoot(root, fromSeq, toSeq, count)`
- [ ] C3B.3: Add `publicContractAddress` to `BlockchainConfig.java`

**Stream C: Daily Anchor Job + Outbox Refactor**
- [ ] C3C.1: Create `DailyAnchorJob.java` with `@Schedule(cron="0 2 * * *")`
- [ ] C3C.2: Refactor `OutboxEvent.targetChain` enum + `BlockchainAnchoringServiceImpl` independent retry per chain
- [ ] C3C.3: Update `CultivationEvent` entity: add `anchored` boolean + `merkleProof` JSON column (Liquibase)
- [ ] C3C.4: Integration test: 50 events → 1 Polygon tx → verify all 50 proofs off-chain

### Files to Modify
| File | Change |
|------|--------|
| `infrastructure/service/MerkleBatchingService.java` | NEW: Interface |
| `infrastructure/service/impl/MerkleBatchingServiceImpl.java` | NEW: Implementation |
| `modules/blockchain/contracts/MerkleAnchor.sol` | NEW: Polygon anchor contract |
| `infrastructure/blockchain/PolygonClient.java` | Encode anchorRoot call |
| `config/BlockchainConfig.java` | Add publicContractAddress |
| `infrastructure/service/impl/DailyAnchorJob.java` | NEW: Cron job |
| `infrastructure/persistence/entity/OutboxEvent.java` | Split targetChain enum |
| `infrastructure/service/impl/BlockchainAnchoringServiceImpl.java` | Independent retry per chain |
| `infrastructure/persistence/entity/CultivationEvent.java` | Add `anchored`, `merkleProof` |
| `db/changes/XXX-add-anchored-proof.sql` | NEW: Liquibase migration |

---

## PHASE 4: POLYGON CONTRACT PRODUCTION (2.5 days)
**Goal:** Harden `MerkleAnchor.sol` for production

### Research Tasks (worker-research)
- [ ] R4.1: Add `onlyOwner`, `pause()`, `emergencyWithdraw()`, timelock for owner change
- [ ] R4.2: Gas optimization review: `anchorRoot` gas estimation, calldata packing
- [ ] R4.3: Write deployment script for Amoy testnet + verification on Polygonscan

### Coder Tasks (worker-coder)
- [ ] C4.1: Finalize `MerkleAnchor.sol` with access control + pause + events
- [ ] C4.2: Deploy to Amoy testnet, verify contract, update config
- [ ] C4.3: Gas benchmark script: measure `gasUsed` for anchorRoot with 100/1000/10000 events
- [ ] C4.4: Update `DailyAnchorJob` to use verified contract address

---

## PHASE 5: API PROOF + VERIFY (2 days)
**Goal:** API returns Merkle proof per leaf; verify service accepts proof

### Coder Tasks (worker-coder)
- [ ] C5.1: Update `ProofBundleView.LeafView` add `proof: List<String>`, `leafIndex: int`
- [ ] C5.2: Update `BlockchainServiceImpl.getProofBundle()` to include proofs from `CultivationEvent.merkleProof`
- [ ] C5.3: Update `TraceServiceImpl.verify()` to accept optional proof parameter for client-side verify
- [ ] C5.4: Integration test: API returns proof → client can verify offline

### Files to Modify
| File | Change |
|------|--------|
| `infrastructure/service/ProofBundleView.java` | Add proof, leafIndex |
| `infrastructure/service/impl/BlockchainServiceImpl.java` | Populate proofs |
| `infrastructure/service/impl/TraceServiceImpl.java` | Accept proof in verify |

---

## PHASE 6: TESTNET → MAINNET (8 days)
**Goal:** Production readiness

### Research Tasks (worker-research)
- [ ] R6.1: Compare Alchemy/Infura/QuickNode free tiers for Polygon mainnet
- [ ] R6.2: Design monitoring: failed anchor alert, confirmation delay, RPC health
- [ ] R6.3: Design disaster recovery: re-org handling, missed batch recovery

### Coder Tasks (worker-coder)
- [ ] C6.1: Amoy load test: 1000 events/day × 7 days, monitor gas, confirmations, errors
- [ ] C6.2: Add `BlockchainHealthCheck` + alerting (email/Slack)
- [ ] C6.3: Mainnet deploy: multisig owner (Gnosis Safe), timelock, emergency pause
- [ ] C6.4: Documentation: API spec, verify guide, disaster recovery runbook

---

## AGENT ASSIGNMENT STRATEGY

### Worker-Research Agents (3 concurrent)
| Agent | Focus |
|-------|-------|
| research-1 | Phase 1, 2: Canonical JSON spec, Besu contract design, Liquibase migrations |
| research-2 | Phase 3: MerkleBatchingService design, Polygon contract design, Outbox refactor |
| research-3 | Phase 4, 6: Production hardening, RPC provider comparison, monitoring design |

### Worker-Coder Agents (4 concurrent, non-overlapping files)
| Agent | Focus | Files Owned |
|-------|-------|-------------|
| coder-1 | Phase 1: Canonical JSON, prevHash, MerkleTreeService | `CanonicalJsonUtil.java`, `CultivationEvent.java`, `MerkleTreeServiceImpl.java`, `QcServiceImpl.java`, `CultivationEventServiceImpl.java` |
| coder-2 | Phase 2: Besu contract, BesuClient | `EventLogAnchor.sol`, `BesuClient.java`, `BlockchainAnchoringServiceImpl.java` (Besu part) |
| coder-3 | Phase 3A: MerkleBatchingService | `MerkleBatchingService.java`, `MerkleBatchingServiceImpl.java` |
| coder-4 | Phase 3B: Polygon contract, PolygonClient | `MerkleAnchor.sol`, `PolygonClient.java`, `BlockchainConfig.java` |
| coder-5 | Phase 3C: DailyAnchorJob, Outbox refactor, CultivationEvent extensions | `DailyAnchorJob.java`, `OutboxEvent.java`, `BlockchainAnchoringServiceImpl.java` (Polygon part), `CultivationEvent.java` (anchored/proof) |
| coder-6 | Phase 5: API Proof + Verify | `ProofBundleView.java`, `BlockchainServiceImpl.java`, `TraceServiceImpl.java` |
| coder-7 | Phase 6: Testnet, monitoring, mainnet | `BlockchainHealthCheck.java`, deployment scripts, docs |

---

## EXECUTION ORDER

```
WEEK 1:
  research-1 → R1.1, R1.2, R1.3
  research-2 → R3.1, R3.2, R3.3, R3.4
  coder-1    → C1.1, C1.2, C1.3, C1.4, C1.5  (depends on R1.1, R1.2, R1.3)
  coder-3    → C3A.1, C3A.2, C3A.3           (depends on R3.1)
  coder-4    → C3B.1, C3B.2, C3B.3           (depends on R3.2)

WEEK 2:
  research-1 → R2.1, R2.2, R2.3
  coder-2    → C2.1, C2.2, C2.3, C2.4, C2.5  (depends on R2.1)
  coder-5    → C3C.1, C3C.2, C3C.3, C3C.4    (depends on R3.3, C3A.1, C3B.1)
  research-3 → R4.1, R4.2, R4.3

WEEK 3:
  coder-4    → C4.1, C4.2, C4.3, C4.4        (depends on R4.1, C3B.1)
  coder-6    → C5.1, C5.2, C5.3, C5.4        (depends on C3C.3, C3A.2)
  research-3 → R6.1, R6.2, R6.3

WEEK 4:
  coder-7    → C6.1, C6.2, C6.3, C6.4        (depends on C4.2, R6.1)
```

---

## VALIDATION GATES (Each Phase)

| Phase | Build Test | Unit Test | Integration Test | Manual Verify |
|-------|------------|-----------|------------------|---------------|
| 1 | `./mvnw -o -q -DskipTests package` | 184+ tests pass | Hash chain 5 events → verify root | Canonical JSON: same input → same hash 100x |
| 2 | Build pass | Contract tests pass | 5 events → Besu chain root = off-chain | Polygonscan shows appendHash calls |
| 3 | Build pass | 1000 events batch test | 50 events → 1 Polygon tx → all proofs verify | Daily cron runs at 02:00 |
| 4 | Build pass | Gas benchmark recorded | Amoy deploy verified on Polygonscan | GasUsed < 100k for anchorRoot |
| 5 | Build pass | Proof verify test | API returns proof → client verify works | ProofBundleView has proof[] |
| 6 | Build pass | Load test 7 days | Mainnet multisig deploy | Monitoring alerts fire |

---

## RISK MITIGATION

| Risk | Mitigation |
|------|------------|
| Canonical JSON breaking existing hashes | Phase 1 only affects NEW events; old events keep old hash (store both or migrate) |
| Besu contract deploy fails | Private chain → can redeploy freely; test on local Besu first |
| Polygon gas price spike | `fetchGasPrice()` with fallback; maxFeePerGas EIP-1559 |
| Daily cron misses batch | Idempotent: `anchored` flag prevents double-anchor; manual trigger endpoint |
| RPC provider rate limit | Free tier sufficient for ~2 tx/day; monitor, upgrade if needed |
| Merkle proof size for 10k events | Proof = log2(10000) ≈ 14 hashes × 32 bytes = 448 bytes — negligible |

---

## DELIVERABLES CHECKLIST

- [ ] `db/changes/XXX-add-prev-hash.sql` — Liquibase migration
- [ ] `db/changes/XXX-add-anchored-proof.sql` — Liquibase migration
- [ ] `common/util/CanonicalJsonUtil.java` — Canonical JSON utility
- [ ] `modules/blockchain/contracts/EventLogAnchor.sol` — Besu hash chain contract
- [ ] `modules/blockchain/contracts/MerkleAnchor.sol` — Polygon anchor contract
- [ ] `infrastructure/service/MerkleBatchingService.java` — Interface
- [ ] `infrastructure/service/impl/MerkleBatchingServiceImpl.java` — Implementation
- [ ] `infrastructure/service/impl/DailyAnchorJob.java` — Cron job
- [ ] `infrastructure/service/impl/BlockchainAnchoringServiceImpl.java` — Refactored
- [ ] `infrastructure/blockchain/BesuClient.java` — Updated
- [ ] `infrastructure/blockchain/PolygonClient.java` — Updated
- [ ] `config/BlockchainConfig.java` — Updated
- [ ] `infrastructure/persistence/entity/CultivationEvent.java` — Extended
- [ ] `infrastructure/persistence/entity/OutboxEvent.java` — Extended
- [ ] `infrastructure/service/ProofBundleView.java` — Extended
- [ ] `infrastructure/service/impl/BlockchainServiceImpl.java` — Updated
- [ ] `infrastructure/service/impl/TraceServiceImpl.java` — Updated
- [ ] Test files for each component
- [ ] Documentation: `docs/blockchain/verify-api.md`, `docs/blockchain/deployment.md`