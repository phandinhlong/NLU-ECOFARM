package jakarta.ecofarm_backend.modules.packaging.facade.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.CursorPageResponse;
import jakarta.ecofarm_backend.common.dto.response.PageResponse;
import jakarta.ecofarm_backend.modules.packaging.dto.ActivateBatchRequest;
import jakarta.ecofarm_backend.modules.packaging.dto.ActivateResponse;
import jakarta.ecofarm_backend.modules.packaging.dto.ExportedBatchCriteria;
import jakarta.ecofarm_backend.modules.packaging.dto.ExportedBatchResponse;
import jakarta.ecofarm_backend.modules.packaging.dto.ExportQrLabelsRequest;
import jakarta.ecofarm_backend.modules.packaging.dto.ExtraQrRequest;
import jakarta.ecofarm_backend.modules.packaging.dto.ExtraQrResponse;
import jakarta.ecofarm_backend.modules.packaging.dto.PackageResponse;
import jakarta.ecofarm_backend.modules.packaging.dto.QrCodeListResponse;
import jakarta.ecofarm_backend.modules.packaging.dto.QrExportHistoryResponse;
import jakarta.ecofarm_backend.modules.packaging.dto.QrLabelResponse;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.common.exception.EntityNotFoundException;
import jakarta.ecofarm_backend.infrastructure.service.PackagingService;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelExportService;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelView;
import jakarta.ecofarm_backend.infrastructure.service.ActivationResult;
import jakarta.ecofarm_backend.infrastructure.service.ExtraQrResult;
import jakarta.ecofarm_backend.infrastructure.service.ExportedBatchPageResult;
import jakarta.ecofarm_backend.infrastructure.service.ExportedBatchView;
import jakarta.ecofarm_backend.infrastructure.service.QrCodePageResult;
import jakarta.ecofarm_backend.infrastructure.service.QrExportResult;
import jakarta.ecofarm_backend.infrastructure.service.AuditLogService;
import jakarta.ecofarm_backend.common.dto.request.AuditLogParam;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.PackageEntity;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;
import jakarta.ecofarm_backend.modules.packaging.facade.PackagingFacade;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.List;

@ApplicationScoped
public class PackagingFacadeImpl implements PackagingFacade {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Inject
    PackagingService packagingService;

    @Inject
    QrLabelExportService qrLabelExportService;

    @Inject
    AuditLogService auditLogService;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.frontend.base.url", defaultValue = "http://localhost:3000")
    String frontendBaseUrl;

    @Override
    @Transactional
    public BaseResponse<ActivateResponse> activateBatch(Long batchId, ActivateBatchRequest request, ActorContext actor) {
        Long actorId = actor != null ? actor.actorId() : null;

        ActivationResult result = packagingService.activateBatch(batchId, request.getUnitCount(), request.getPublishPublic(), request.getVersion(), actorId);

        auditLogService.persist(buildAuditLog(AuditLogParam.builder()
                .actorId(actorId)
                .action("BATCH_ACTIVATE")
                .entity("batches")
                .entityId(batchId)
                .detail(toJson(result.auditDetail()))
                .ipAddr(actor != null ? actor.ipAddr() : null)
                .build()));

        PackageResponse pkgResp = PackageResponse.builder()
                .id(result.pkg().getId())
                .batchId(result.pkg().getBatch() != null ? result.pkg().getBatch().getId() : null)
                .packageCode(result.pkg().getPackageCode())
                .unitCount(result.pkg().getUnitCount())
                .packedBy(result.pkg().getPackedBy() != null ? result.pkg().getPackedBy().getId() : null)
                .packedAt(result.pkg().getPackedAt())
                .build();

        ActivateResponse response = ActivateResponse.builder()
                .batchId(batchId)
                .status(result.batch().getStatus() != null ? result.batch().getStatus().name() : null)
                .packageInfo(pkgResp)
                .snapshotId(result.snapshot().getId())
                .merkleRoot(result.merkleRoot())
                .leafCount(result.leafCount())
                .statusUrl("/api/v1/block-chain/batches/" + batchId + "/anchor-status")
                .build();

        return BaseResponse.build(response);
    }

    @Override
    @Transactional
    public byte[] exportQrLabels(Long batchId, ExportQrLabelsRequest request, ActorContext actor) {
        QrExportResult result = packagingService.prepareQrExport(batchId, request.isReprint(), request.getFromSerial(), request.getToSerial(), request.getFormat());

        auditLogService.persist(buildAuditLog(AuditLogParam.builder()
                .actorId(actor != null ? actor.actorId() : null)
                .action(result.auditAction())
                .entity("packages")
                .entityId(result.pkg().getId())
                .detail(toJson(result.auditDetail()))
                .ipAddr(actor != null ? actor.ipAddr() : null)
                .build()));

        return switch (result.format()) {
            case "zpl" -> qrLabelExportService.exportZpl(result.batch(), result.codesToPrint(), result.reprint(), frontendBaseUrl);
            case "csv" -> qrLabelExportService.exportCsv(result.batch(), result.codesToPrint(), result.reprint(), frontendBaseUrl);
            default -> qrLabelExportService.exportPdf(result.batch(), result.codesToPrint(), result.reprint(), frontendBaseUrl);
        };
    }

    @Override
    @Transactional
    public BaseResponse<QrLabelResponse> previewQrLabel(Long batchId, Integer serial) {
        QrLabelView view = packagingService.previewQrLabel(batchId, serial);
        return BaseResponse.build(mapToQrLabelResponse(view));
    }

    @Override
    @Transactional
    public BaseResponse<List<QrLabelResponse>> listQrLabels(Long batchId) {
        List<QrLabelView> views = packagingService.listQrLabels(batchId);
        List<QrLabelResponse> responses = views.stream().map(this::mapToQrLabelResponse).toList();
        return BaseResponse.build(responses);
    }

    @Override
    public BaseResponse<QrCodeListResponse> findQrCodesPage(Long batchId, int page, int size, String keyword) {
        QrCodePageResult result = packagingService.findQrCodesPage(batchId, page, size, keyword);

        List<QrCodeListResponse.QrCodeItem> items = result.codes().stream()
                .map(qr -> {
                    QrLabelView labelView = qrLabelExportService.buildLabelPreview(result.batch(), result.pkg().getId(), qr, frontendBaseUrl);
                    return QrCodeListResponse.QrCodeItem.builder()
                            .packageId(result.pkg().getId())
                            .serial(qr.getSerial())
                            .code(qr.getCode())
                            .status(qr.getStatus())
                            .signed(qr.getSignedPayload() != null && qr.getSignature() != null)
                            .signedAt(qr.getSignedAt())
                            .printedAt(qr.getPrintedAt())
                            .scanCount(qr.getScanCount())
                            .lastScannedAt(qr.getLastScannedAt())
                            .reprintCount(qr.getReprintCount())
                            .traceUrl(labelView.traceUrl())
                            .build();
                })
                .toList();

        QrCodeListResponse body = QrCodeListResponse.builder()
                .batchId(batchId)
                .batchCode(result.batch().getBatchCode())
                .declaredUnitCount(result.pkg() != null ? result.pkg().getUnitCount() : 0)
                .totalCodes(result.totalCodes())
                .signedCodes(result.signedCodes())
                .fromSerial(result.fromSerial())
                .toSerial(result.toSerial())
                .totalScans(result.totalScans())
                .page(new PageResponse<>(items, page, size, result.total()))
                .build();

        return BaseResponse.build(body);
    }

    @Override
    public BaseResponse<CursorPageResponse<ExportedBatchResponse>> findExportedBatches(ExportedBatchCriteria criteria) {
        ExportedBatchPageResult result = packagingService.findExportedBatches(
                criteria.getBatchCodeFilter().orElse(null),
                criteria.getLastIndexFilter().orElse(null),
                ExportedBatchCriteria.LENGTH);

        List<ExportedBatchResponse> content = result.content().stream()
                .map(this::mapToExportedBatchResponse)
                .toList();

        return BaseResponse.build(new CursorPageResponse<>(content, result.lastIndex(), result.hasMore()));
    }

    @Override
    public BaseResponse<List<QrExportHistoryResponse>> findQrExportHistory(Long batchId) {
        List<AuditLog> logs = packagingService.findQrExportHistory(batchId);
        List<QrExportHistoryResponse> history = logs.stream()
                .map(log -> QrExportHistoryResponse.builder()
                        .id(log.getId())
                        .action(log.getAction())
                        .actorId(log.getActor() != null ? log.getActor().getId() : null)
                        .actorName(log.getActor() != null ? log.getActor().getFullName() : null)
                        .packageId(log.getEntityId())
                        .detail(log.getDetail())
                        .ipAddr(log.getIpAddr())
                        .createdAt(log.getCreatedAt())
                        .build())
                .toList();
        return BaseResponse.build(history);
    }

    @Override
    @Transactional
    public BaseResponse<ExtraQrResponse> generateExtraQrCodes(Long batchId, ExtraQrRequest request, ActorContext actor) {
        Long actorId = actor != null ? actor.actorId() : null;

        ExtraQrResult result = packagingService.generateExtraQrCodes(batchId, request.getExtraCount(), request.getReason(), actorId);

        auditLogService.persist(buildAuditLog(AuditLogParam.builder()
                .actorId(actorId)
                .action("QR_EXTRA_GENERATED")
                .entity("packages")
                .entityId(result.pkg().getId())
                .detail(toJson(result.auditDetail()))
                .ipAddr(actor != null ? actor.ipAddr() : null)
                .build()));

        ExtraQrResponse resp = ExtraQrResponse.builder()
                .batchId(batchId)
                .packageId(result.pkg().getId())
                .previousUnitCount(result.previousUnitCount())
                .addedCount(result.addedCount())
                .totalUnitCount(result.totalUnitCount())
                .fromSerial(result.fromSerial())
                .toSerial(result.toSerial())
                .reason(result.reason())
                .codes(result.extraCodes().stream().map(QrCode::getCode).toList())
                .build();

        return BaseResponse.build(resp);
    }

    private QrLabelResponse mapToQrLabelResponse(QrLabelView view) {
        return QrLabelResponse.builder()
                .batchId(view.batchId())
                .batchCode(view.batchCode())
                .packageId(view.packageId())
                .serial(view.serial())
                .code(view.code())
                .traceUrl(view.traceUrl())
                .signed(view.signed())
                .signedAt(view.signedAt())
                .build();
    }

    private ExportedBatchResponse mapToExportedBatchResponse(ExportedBatchView view) {
        return ExportedBatchResponse.builder()
                .batchId(view.batchId())
                .batchCode(view.batchCode())
                .status(view.status())
                .greenhouseName(view.greenhouseName())
                .varietyName(view.varietyName())
                .harvestDate(view.harvestDate())
                .activatedAt(view.activatedAt())
                .packageId(view.packageId())
                .packageCode(view.packageCode())
                .unitCount(view.unitCount())
                .qrTotal(view.qrTotal())
                .qrPrinted(view.qrPrinted())
                .qrGenerated(view.qrGenerated())
                .reprintTotal(view.reprintTotal())
                .anchorStatus(view.anchorStatus())
                .privateTxHash(view.privateTxHash())
                .publicTxHash(view.publicTxHash())
                .build();
    }

    private AuditLog buildAuditLog(AuditLogParam param) {
        if (param == null) return null;
        return AuditLog.builder()
                .action(param.getAction())
                .entity(param.getEntity())
                .entityId(param.getEntityId())
                .detail(param.getDetail())
                .ipAddr(param.getIpAddr())
                .build();
    }

    private String toJson(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            return String.valueOf(obj);
        }
    }
}
