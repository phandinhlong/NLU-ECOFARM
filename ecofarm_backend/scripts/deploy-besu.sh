#!/usr/bin/env bash
# Deploy EventLogAnchor.sol to Besu private chain
# Usage: ./deploy-besu.sh [rpc_url] [private_key]
# Example: ./deploy-besu.sh http://localhost:8545 0xac0974bec39a17e36ba4a6b4d238ff944bacb478cbed5efcae784d7bf4f2ff80

set -euo pipefail

RPC_URL="${1:-http://localhost:8545}"
PRIVATE_KEY="${2:-}"
CONTRACT_PATH="src/main/java/jakarta/ecofarm_backend/modules/blockchain/contracts/EventLogAnchor.sol"
CONTRACT_NAME="EventLogAnchor"

if [[ -z "$PRIVATE_KEY" ]]; then
    echo "ERROR: PRIVATE_KEY required"
    echo "Usage: $0 <rpc_url> <private_key>"
    exit 1
fi

echo "Deploying $CONTRACT_NAME to Besu at $RPC_URL..."

forge create "$CONTRACT_PATH:$CONTRACT_NAME" \
    --rpc-url "$RPC_URL" \
    --private-key "$PRIVATE_KEY" \
    --broadcast \
    --verify \
    --etherscan-api-key "" \
    2>&1 | tee deploy-besu.log

echo ""
echo "Deployment complete. Contract address:"
grep -oE '0x[a-fA-F0-9]{40}' deploy-besu.log | tail -1