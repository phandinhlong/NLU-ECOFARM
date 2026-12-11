package jakarta.ecofarm_backend.infrastructure.persistence.entity;

import jakarta.ecofarm_backend.common.enums.GreenhouseStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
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
@Table(name = "green_houses")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class Greenhouse extends BaseEntity {

    @Column(name = "code", nullable = false, length = 32)
    private String code;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "gps_lat")
    private Double gpsLat;

    @Column(name = "gps_lng")
    private Double gpsLng;

    @Column(name = "area_m2")
    private Double areaM2;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    @Setter(AccessLevel.NONE)
    private GreenhouseStatus status;

    @Transient
    private Long batchCount;

    @JsonIgnore
    @OneToMany(mappedBy = "greenhouse", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Batch> batches = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "greenhouse", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Certificate> certificates = new ArrayList<>();

    public void applyStatus(GreenhouseStatus next) {
        this.status = next;
    }

    @Override
    public String toString() {
        return "Greenhouse{id=" + getId() + ", code='" + code + "', name='" + name + "'}";
    }
}
