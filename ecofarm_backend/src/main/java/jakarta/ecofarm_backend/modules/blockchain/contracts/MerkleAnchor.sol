// SPDX-License-Identifier: MIT
pragma solidity ^0.8.20;

contract MerkleAnchor {
    error NotOwner();
    error BatchAlreadyAnchored(bytes32 batchId);
    error BatchNotFound(bytes32 batchId);
    error ZeroOwner();

    address public owner;

    struct BatchAnchor {
        bytes32 root;
        uint64 fromSeq;
        uint64 toSeq;
        uint32 count;
        uint256 timestamp;
        bool anchored;
    }

    mapping(bytes32 => BatchAnchor) public anchors;

    event RootAnchored(bytes32 indexed batchId, bytes32 root, uint64 fromSeq, uint64 toSeq, uint32 count, uint256 timestamp);
    event RootUpdated(bytes32 indexed batchId, bytes32 root, uint64 fromSeq, uint64 toSeq, uint32 count, uint256 timestamp);
    event OwnershipTransferred(address indexed previousOwner, address indexed newOwner);

    modifier onlyOwner() {
        if (msg.sender != owner) revert NotOwner();
        _;
    }

    constructor() {
        owner = msg.sender;
        emit OwnershipTransferred(address(0), msg.sender);
    }

    function anchorRoot(bytes32 batchId, bytes32 root, uint64 fromSeq, uint64 toSeq, uint32 count) external onlyOwner {
        if (anchors[batchId].anchored) revert BatchAlreadyAnchored(batchId);
        anchors[batchId] = BatchAnchor({root: root, fromSeq: fromSeq, toSeq: toSeq, count: count, timestamp: block.timestamp, anchored: true});
        emit RootAnchored(batchId, root, fromSeq, toSeq, count, block.timestamp);
    }

    function updateRoot(bytes32 batchId, bytes32 root, uint64 fromSeq, uint64 toSeq, uint32 count) external onlyOwner {
        if (!anchors[batchId].anchored) revert BatchNotFound(batchId);
        anchors[batchId] = BatchAnchor({root: root, fromSeq: fromSeq, toSeq: toSeq, count: count, timestamp: block.timestamp, anchored: true});
        emit RootUpdated(batchId, root, fromSeq, toSeq, count, block.timestamp);
    }

    function getRoot(bytes32 batchId) external view returns (bytes32 root, uint64 fromSeq, uint64 toSeq, uint32 count, uint256 timestamp) {
        BatchAnchor storage a = anchors[batchId];
        if (!a.anchored) revert BatchNotFound(batchId);
        return (a.root, a.fromSeq, a.toSeq, a.count, a.timestamp);
    }

    function verify(bytes32 batchId, bytes32 leaf, bytes32[] calldata proof) external view returns (bool) {
        BatchAnchor storage a = anchors[batchId];
        if (!a.anchored) revert BatchNotFound(batchId);
        return _verify(proof, a.root, leaf);
    }

    function transferOwnership(address newOwner) external onlyOwner {
        if (newOwner == address(0)) revert ZeroOwner();
        emit OwnershipTransferred(owner, newOwner);
        owner = newOwner;
    }

    /// @notice Verify a Merkle proof
    /// @param proof Array of sibling hashes from leaf to root
    /// @param root Expected Merkle root
    /// @param leaf Leaf value to verify
    /// @return true if proof is valid
    function _verify(bytes32[] memory proof, bytes32 root, bytes32 leaf) internal pure returns (bool) {
        bytes32 computedHash = leaf;
        for (uint256 i = 0; i < proof.length; i++) {
            bytes32 proofElement = proof[i];
            if (computedHash <= proofElement) {
                computedHash = keccak256(abi.encodePacked(computedHash, proofElement));
            } else {
                computedHash = keccak256(abi.encodePacked(proofElement, computedHash));
            }
        }
        return computedHash == root;
    }
}