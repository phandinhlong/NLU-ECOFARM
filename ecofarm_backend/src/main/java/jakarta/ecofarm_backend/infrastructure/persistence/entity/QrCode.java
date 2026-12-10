package jakarta.ecofarm_backend.infrastructure.persistence.entity;

import jakarta.ecofarm_backend.common.enums.QrCodeEvent;
import jakarta.ecofarm_backend.common.enums.QrCodeStatus;
import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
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

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "package_id", foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @JsonIgnore
    private PackageEntity pkg;

    @Column(name = "code", unique = true)
    private String code;

    @Column(name = "serial")
    private Integer serial;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    @Setter(AccessLevel.NONE)
    private QrCodeStatus status;

    @Column(name = "printed_at")
    private Long printedAt;

    @Column(name = "scan_count", nullable = false)
    private Integer scanCount = 0;

    @Column(name = "last_scanned_at")
    private Long lastScannedAt;

    @Column(name = "reprint_count", nullable = false)
    private Integer reprintCount = 0;

    @Column(name = "signing_kid", length = 32)
    private String signingKid;

    @Column(name = "signed_payload", columnDefinition = "TEXT")
    private String signedPayload;

    @Column(name = "signature", length = 128)
    private String signature;

    @Column(name = "signed_at")
    private Long signedAt;

    @Column(name = "signature_alg", length = 32)
    private String signatureAlg;

    @OneToMany(mappedBy = "qrCode", fetch = FetchType.LAZY)
    @Builder.Default
    private List<QrScanLog> scanLogs = new ArrayList<>();

    public QrCodeStatus fire(QrCodeEvent event) {
        if (status == null) {
            throw new IllegalStateException("Cannot fire event " + event + " on null status");
        }
        QrCodeStatus target = status.fire(event);
        this.status = target;
        return target;
    }

    public boolean canFire(QrCodeEvent event) {
        return status != null && status.canFire(event);
    }

    public void applyStatus(QrCodeStatus next) {
        this.status = next;
    }

    @Override
    public String toString() {
        return "QrCode{id=" + getId() + ", code='" + code + "', serial=" + serial + "}";
    }
}
