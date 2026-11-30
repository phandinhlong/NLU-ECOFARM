package jakarta.ecofarm_backend.infrastructure.service;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.List;
import java.util.Optional;

public interface QrSigningKeyRegistry {

    record SigningKey(String kid, PrivateKey privateKey, PublicKey publicKey) {
    }

    record PublicKeyInfo(String kid, String alg, String publicKey, String status) {
    }

    SigningKey activeKey();

    Optional<PublicKey> findPublicKey(String kid);

    List<PublicKeyInfo> publicKeys();

    String activeKid();
}
