# EcoFarm Blockchain Deployment Guide

## Architecture

Two-chain anchoring:

- **Besu (private)** — append-only hash chain via `EventLogAnchor.sol`. Each event transaction carries `appendHash(bytes32 eventHash, bytes32 prevHash)`; contract enforces `prevHash == eventHashes[length-1]` (chain integrity on-chain). Every event anchors individually.
- **Polygon Amoy (public)** — daily Merkle batching via `MerkleAnchor.sol`. A cron job at 02:00 batches unanchored confirmed events per batch, computes a Merkle root (OZ-style sorted-pair keccak256), and submits `anchorRoot(bytes32 batchId, bytes32 root, uint64 fromSeq, uint64 toSeq, uint32 count)`.

## Prerequisites

- [Foundry](https://book.getfoundry.sh/getting-started/installation) (forge, cast, anvil)
- Java 17 (`JAVA_HOME=$HOME/.jdks/jbr-17.0.14`)
- Maven wrapper (`./mvnw`)

## Contracts

| Contract | Chain | Purpose |
|----------|-------|---------|
| `EventLogAnchor.sol` | Besu (private) | Append-only event hash chain; prevHash enforcement |
| `MerkleAnchor.sol` | Polygon Amoy (public) | Daily Merkle root per batch + inline proof verifier |

Contracts live in `src/main/java/jakarta/ecofarm_backend/modules/blockchain/contracts/`.

## Deploy

### 1. Besu (private chain)

```bash
chmod +x scripts/deploy-besu.sh
./scripts/deploy-besu.sh http://localhost:8545 $PRIVATE_ACCOUNT_KEY
```

### 2. Polygon Amoy (public chain)

```bash
chmod +x scripts/deploy-polygon.sh
./scripts/deploy-polygon.sh https://polygon-amoy-bor-rpc.publicnode.com $PUBLIC_ACCOUNT_KEY 80002
```

Get test MATIC from [Amoy faucet](https://faucet.polygon.technology/).

## Environment

```bash
# Besu private chain
PRIVATE_RPC_ENDPOINT=http://localhost:8545
PRIVATE_NETWORK_ID=1337
PRIVATE_ACCOUNT_KEY=0x...          # deployer key, also used for appendHash txs
PRIVATE_CONTRACT_ADDRESS=0x...     # from deploy-besu.sh output
PRIVATE_GAS_PRICE=1000000000       # 1 gwei

# Polygon Amoy
PUBLIC_RPC_ENDPOINT=https://polygon-amoy-bor-rpc.publicnode.com
PUBLIC_CHAIN_ID=80002
PUBLIC_ACCOUNT_KEY=0x...           # deployer key, also used for anchorRoot txs
PUBLIC_CONTRACT_ADDRESS=0x...      # from deploy-polygon.sh output
```

Do NOT commit private keys. Set them in `.env` (gitignored) or the deployment secret manager.

## Verification API

| Endpoint | Auth | Description |
|----------|------|-------------|
| `GET /v1/block-chain/batches/{batchId}/proof-bundle` | PACKER/ENGINEER/ADMIN | Proof bundle: leaves, proofs, events, anchor |
| `POST /v1/block-chain/verify-proof` | ADMIN/ENGINEER/PACKER | Verify `{leaf, proof, expectedRoot, chainId, contractAddress}` against on-chain root |
| `GET /v1/ver/proof-bundle/{code}` | QUALITY_CONTROL/ADMIN | QR-code trace + proof bundle + verify result |

`POST /verify-proof` response:

```json
{
  "valid": true,
  "computedRoot": "0x...",
  "expectedRoot": "0x...",
  "onChainRoot": "0x...",
  "onChainMatch": true,
  "message": "Proof valid and matches on-chain root"
}
```

## Job schedule

`DailyAnchorJob` runs at 02:00 daily (`@Schedule(second="0", minute="0", hour="2")`):
1. Find batches with `publishPublic=true` and unanchored `CONFIRMED` events
2. Build Merkle batch (leaf = `keccak256(salt:seq:eventHash:prevHash)`, node = sorted-pair)
3. Submit `anchorRoot` outbox event → Polygon
4. Mark events `anchored=true` + store Merkle proofs
5. Create `MerkleSnapshot`

Idempotent via `existsPendingByBatchIdHashAndRange`.

## Build & test

```bash
export JAVA_HOME=$HOME/.jdks/jbr-17.0.14
./mvnw -o clean test        # 200+ tests
./mvnw -o -DskipTests package
```

## Hash chain verification

1. Client fetches proof bundle for batch
2. For each leaf: `current = leaf; for sibling in proof: current = keccak256(min(current,sibling) || max(current,sibling))`
3. `current == merkleRoot` → valid
4. `merkleRoot == getRoot(batchIdHash).root` on `MerkleAnchor` → on-chain verified

`batchIdHash = keccak256(batchCode)` (as submitted to contract).
