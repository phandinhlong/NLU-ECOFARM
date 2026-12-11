#!/usr/bin/env bash
# Deploy MerkleAnchor.sol to Polygon Amoy
# Usage: ./deploy-polygon.sh [rpc_url] [private_key] [chain_id]
# Example: ./deploy-polygon.sh https://polygon-amoy-bor-rpc.publicnode.com 0x... 80002

set -euo pipefail

RPC_URL="${1:-https://polygon-amoy-bor-rpc.publicnode.com}"
PRIVATE_KEY="${2:-}"
CHAIN_ID="${3:-80002}"
CONTRACT_PATH="src/main/java/jakarta/ecofarm_backend/modules/blockchain/contracts/MerkleAnchor.sol"
CONTRACT_NAME="MerkleAnchor"

if [[ -z "$PRIVATE_KEY" ]]; then
    echo "ERROR: PRIVATE_KEY required"
    echo "Usage: $0 <rpc_url> <private_key> [chain_id]"
    exit 1
fi

echo "Deploying $CONTRACT_NAME to Polygon Amoy (chain $CHAIN_ID) at $RPC_URL..."

forge create "$CONTRACT_PATH:$CONTRACT_NAME" \
    --rpc-url "$RPC_URL" \
    --private-key "$PRIVATE_KEY" \
    --chain "$CHAIN_ID" \
    --broadcast \
    --verify \
    --verifier-url "https://api-amoy.polygonscan.com/api" \
    --verifier blockscout \
    2>&1 | tee deploy-polygon.log

echo ""
echo "Deployment complete. Contract address:"
grep -oE '0x[a-fA-F0-9]{40}' deploy-polygon.log | tail -1