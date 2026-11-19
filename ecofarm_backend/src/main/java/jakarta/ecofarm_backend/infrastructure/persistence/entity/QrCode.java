package jakarta.ecofarm_backend.infrastructure.persistence.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "qr_codes")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class QrCode extends BaseEntity {

    // JPA relation thay cho DB foreign key (packages.id)
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "package_id", foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @JsonIgnore
    private PackageEntity pkg;

    @Column(name = "code", unique = true)
    private String code;

    @Column(name = "serial")
    private Integer serial;

    @Column(name = "status")
    private String status;

    @Column(name = "printed_at")
    private Long printedAt;

    @Column(name = "scan_count", nullable = false)
    private Integer scanCount = 0;

    @Column(name = "last_scanned_at")
    private Long lastScannedAt;

    @Column(name = "reprint_count", nullable = false)
    private Integer reprintCount = 0;

    /** kid của khoá Ed25519 đã ký tem này. NULL với tem in trước khi bật ký số. */
    @Column(name = "signing_kid", length = 32)
    private String signingKid;

    /** Payload canonical EF1 đã ký, giữ nguyên byte-for-byte để đối chiếu lại. */
    @Column(name = "signed_payload", columnDefinition = "TEXT")
    private String signedPayload;

    /** Chữ ký Ed25519 base64url (không padding). */
    @Column(name = "signature", length = 128)
    private String signature;

    /** Thời điểm ký tem, epoch milliseconds. */
    @Column(name = "signed_at")
    private Long signedAt;

    @Column(name = "signature_alg", length = 32)
    private String signatureAlg;

    @OneToMany(mappedBy = "qrCode", fetch = FetchType.LAZY)
    @Builder.Default
    private List<QrScanLog> scanLogs = new ArrayList<>();

    @Override
    public String toString() {
        return "QrCode{id=" + getId() + ", code='" + code + "', serial=" + serial + "}";
    }
}
