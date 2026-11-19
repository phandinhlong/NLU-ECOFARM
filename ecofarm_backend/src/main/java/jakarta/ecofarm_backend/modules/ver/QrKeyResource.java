package jakarta.ecofarm_backend.modules.ver;

import jakarta.ecofarm_backend.infrastructure.service.QrSigningKeyRegistry;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.CacheControl;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Công bố public key Ed25519 để app xác thực chữ ký tem QR.
 * Không bao giờ trả private key.
 */
@Path("/qr")
@Produces(MediaType.APPLICATION_JSON)
public class QrKeyResource {

    @Inject
    private QrSigningKeyRegistry keyRegistry;

    @GET
    @Path("/keys")
    public Response keys() {
        List<Map<String, String>> keys = new ArrayList<>();
        for (QrSigningKeyRegistry.PublicKeyInfo info : keyRegistry.publicKeys()) {
            Map<String, String> key = new LinkedHashMap<>();
            key.put("kid", info.kid());
            key.put("alg", info.alg());
            key.put("publicKey", info.publicKey());
            key.put("status", info.status());
            keys.add(key);
        }

        CacheControl cacheControl = new CacheControl();
        cacheControl.setMaxAge(3600);

        return Response.ok(Map.of("keys", keys)).cacheControl(cacheControl).build();
    }
}
