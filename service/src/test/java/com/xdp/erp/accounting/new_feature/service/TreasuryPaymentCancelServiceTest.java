package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.dto.TransCancelResult;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TransactionPaymentHistoryRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryDetailsRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.request.CancelMultiTransHeaderRequest;
import com.xdp.erp.accounting.service.ApTransHeaderService;
import com.xdp.erp.accounting.service.ArTransHeaderService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for TreasuryPaymentCancelService & TreasuryPaymentService Cancel Sync")
class TreasuryPaymentCancelServiceTest {

    private static final Long CID = 100L;
    private static final String UID = "user-01";

    @Nested
    @DisplayName("TreasuryPaymentCancelService Tests")
    class CancelOrchestratorTests {

        @Mock
        private TreasuryPaymentRepo treasuryPaymentRepo;
        @Mock
        private TreasuryPaymentService treasuryPaymentService;
        @Mock
        private ApTransHeaderService apTransHeaderService;
        @Mock
        private ArTransHeaderService arTransHeaderService;
        @Mock
        private GlTransHeaderService glTransHeaderService;
        @Mock
        private TreasuryHeaderService treasuryHeaderService;
        @Mock
        private ApplicationContext applicationContext;

        @InjectMocks
        private TreasuryPaymentCancelService cancelService;

        private TreasuryPayment buildPayment(Long id, String refType, Long refId, Integer stage, Integer cancelStatus) {
            TreasuryPayment p = TreasuryPayment.builder()
                    .id(id)
                    .documentNumber("DOC-" + id)
                    .docDate(Instant.now())
                    .postingDate(Instant.now())
                    .treasuryType(1)
                    .typeCreate(3)
                    .currencyId(1L)
                    .transactionAmount(BigDecimal.valueOf(1000))
                    .localAmount(BigDecimal.valueOf(1000))
                    .referenceTransaction(refType)
                    .referenceTransactionId(refId)
                    .transactionStage(stage)
                    .cancelStatus(cancelStatus)
                    .build();
            p.setCompanyId(CID);
            p.setStatus(Constants.ENTITY_ACTIVE);
            return p;
        }

        @Test
        @DisplayName("checkCancel fails when voucher is not approved")
        void checkCancel_notApproved_throws() {
            TreasuryPayment draft = buildPayment(1L, "AP", 10L, Constants.TRANSACTION_HEADER_STATUS.draft.v(), 0);
            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 1L)).thenReturn(Optional.of(draft));

            BusinessException ex = assertThrows(BusinessException.class, () -> cancelService.checkCancel(CID, 1L));
            assertEquals(Constants.ValidationCode.cancel_document_not_approved.getMsg(), ex.getMessage());
        }

        @Test
        @DisplayName("checkCancel fails when voucher is already canceled or is a cancel voucher")
        void checkCancel_invalidCancelStatus_throws() {
            TreasuryPayment canceled = buildPayment(1L, "AP", 10L, Constants.TRANSACTION_HEADER_STATUS.approved.v(), Constants.CANCEL_STATUS_CANCEL);
            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 1L)).thenReturn(Optional.of(canceled));

            BusinessException ex1 = assertThrows(BusinessException.class, () -> cancelService.checkCancel(CID, 1L));
            assertEquals(Constants.ValidationCode.cancel_document_invalid_cancel_status.getMsg(), ex1.getMessage());

            TreasuryPayment openCancel = buildPayment(2L, "AR", 20L, Constants.TRANSACTION_HEADER_STATUS.approved.v(), Constants.CANCEL_STATUS_OPEN);
            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 2L)).thenReturn(Optional.of(openCancel));

            BusinessException ex2 = assertThrows(BusinessException.class, () -> cancelService.checkCancel(CID, 2L));
            assertEquals(Constants.ValidationCode.cancel_document_invalid_cancel_status.getMsg(), ex2.getMessage());
        }

        @Test
        @DisplayName("checkCancel fails when active cancel TreasuryPayment already exists")
        void checkCancel_pendingCancelExists_throws() {
            TreasuryPayment root = buildPayment(1L, "AP", 10L, Constants.TRANSACTION_HEADER_STATUS.approved.v(), 0);
            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 1L)).thenReturn(Optional.of(root));
            when(treasuryPaymentRepo.existsByCompanyIdAndStatusAndCancelFromIdAndCancelStatusAndTransactionStageNot(
                    CID, Constants.ENTITY_ACTIVE, 1L, Constants.CANCEL_STATUS_OPEN, Constants.TRANSACTION_HEADER_STATUS.reject.v()))
                    .thenReturn(true);

            BusinessException ex = assertThrows(BusinessException.class, () -> cancelService.checkCancel(CID, 1L));
            assertEquals(Constants.ValidationCode.cancellation_record_already_exists.getMsg(), ex.getMessage());
        }

        @Test
        @DisplayName("checkCancel delegates to AP/AR/GL/TREASURY_HEADER and succeeds when valid")
        void checkCancel_delegatesAndSucceeds() {
            TreasuryPayment ap = buildPayment(1L, "AP", 10L, Constants.TRANSACTION_HEADER_STATUS.approved.v(), null);
            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 1L)).thenReturn(Optional.of(ap));
            when(apTransHeaderService.checkCancelById(CID, 10L)).thenReturn(null);

            assertEquals("success", cancelService.checkCancel(CID, 1L));

            TreasuryPayment ar = buildPayment(2L, "AR", 20L, Constants.TRANSACTION_HEADER_STATUS.approved.v(), 0);
            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 2L)).thenReturn(Optional.of(ar));
            when(arTransHeaderService.checkCancelById(CID, 20L))
                    .thenReturn(Constants.ValidationCode.cancel_document_is_referenced);

            BusinessException ex = assertThrows(BusinessException.class, () -> cancelService.checkCancel(CID, 2L));
            assertEquals(Constants.ValidationCode.cancel_document_is_referenced.getMsg(), ex.getMessage());
        }

        @Test
        @DisplayName("cancelMulti handles AP/GL/TREASURY_HEADER successes and AR failure independently")
        @SuppressWarnings("unchecked")
        void cancelMulti_mixedResults() {
            TreasuryPayment apRoot = buildPayment(1L, "AP", 10L, Constants.TRANSACTION_HEADER_STATUS.approved.v(), 0);
            TreasuryPayment arBlocked = buildPayment(2L, "AR", 20L, Constants.TRANSACTION_HEADER_STATUS.approved.v(), 0);
            TreasuryPayment glRoot = buildPayment(3L, "GL", 30L, Constants.TRANSACTION_HEADER_STATUS.approved.v(), 0);
            TreasuryPayment thRoot = buildPayment(4L, "TREASURY_HEADER", 40L, Constants.TRANSACTION_HEADER_STATUS.approved.v(), 0);

            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 1L)).thenReturn(Optional.of(apRoot));
            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 2L)).thenReturn(Optional.of(arBlocked));
            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 3L)).thenReturn(Optional.of(glRoot));
            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 4L)).thenReturn(Optional.of(thRoot));

            when(apTransHeaderService.checkCancelById(CID, 10L)).thenReturn(null);
            when(arTransHeaderService.checkCancelById(CID, 20L))
                    .thenReturn(Constants.ValidationCode.cancel_document_is_referenced);
            when(glTransHeaderService.checkCancelById(CID, 30L)).thenReturn(null);
            when(treasuryHeaderService.checkCancelById(CID, 40L)).thenReturn(null);

            when(applicationContext.getBean(TreasuryPaymentCancelService.class)).thenReturn(cancelService);

            ApTransHeaderDTO apCancel = new ApTransHeaderDTO();
            apCancel.setId(110L);
            apCancel.setDocumentNumber("PC-CANCEL-1");
            when(apTransHeaderService.createCancelDraft(CID, UID, 10L, Constants.TRANSACTION_POSTING_TYPE.invert.v()))
                    .thenReturn(apCancel);

            GlTransHeader glCancel = new GlTransHeader();
            glCancel.setId(130L);
            glCancel.setDocumentNumber("GL-CANCEL-3");
            when(glTransHeaderService.createCancelDraft(CID, UID, 30L, Constants.TRANSACTION_POSTING_TYPE.invert.v()))
                    .thenReturn(glCancel);

            TreasuryHeaderDTO thCancel = new TreasuryHeaderDTO();
            thCancel.setId(140L);
            thCancel.setDocumentNumber("TH-CANCEL-4");
            when(treasuryHeaderService.createCancelDraft(CID, UID, 40L, Constants.TRANSACTION_POSTING_TYPE.invert.v()))
                    .thenReturn(thCancel);

            when(treasuryPaymentService.create(eq(CID), eq(UID), any(TreasuryPaymentDTO.class)))
                    .thenAnswer(inv -> {
                        TreasuryPaymentDTO dto = inv.getArgument(2);
                        dto.setId(dto.getReferenceTransactionId() + 1000);
                        return dto;
                    });

            CancelMultiTransHeaderRequest req = new CancelMultiTransHeaderRequest(
                    List.of(1L, 2L, 3L, 4L), Constants.TRANSACTION_POSTING_TYPE.invert.v());
            Map<String, Object> result = cancelService.cancelMulti(CID, UID, req);

            List<TransCancelResult> success = (List<TransCancelResult>) result.get("success");
            List<TransCancelResult> failed = (List<TransCancelResult>) result.get("failed");
            assertEquals(3, success.size());
            assertEquals(1, failed.size());
            assertEquals(2L, failed.getFirst().getId());
            assertEquals(Constants.ValidationCode.cancel_document_is_referenced.getCode(), failed.getFirst().getErrorCode());

            ArgumentCaptor<TreasuryPaymentDTO> createdCaptor = ArgumentCaptor.forClass(TreasuryPaymentDTO.class);
            verify(treasuryPaymentService, times(3)).create(eq(CID), eq(UID), createdCaptor.capture());
            for (TreasuryPaymentDTO dto : createdCaptor.getAllValues()) {
                assertEquals(Constants.CANCEL_STATUS_OPEN, dto.getCancelStatus());
                assertNotNull(dto.getCancelFromId());
                assertTrue(dto.getRootDocumentNumber().startsWith("DOC-"));
            }
        }
    }

    @Nested
    @DisplayName("TreasuryPaymentService Sync & Delete Tests")
    class TreasuryPaymentSyncTests {

        @Mock
        private CommonErrorLogService commonErrorLogService;
        @Mock
        private WorkflowService workflowService;
        @Mock
        private TreasuryImportService treasuryImportService;
        @Mock
        private TreasuryPaymentRepo treasuryPaymentRepo;
        @Mock
        private ApTransHeaderRepo apTransHeaderRepo;
        @Mock
        private ApTransDetailsRepo apTransDetailsRepo;
        @Mock
        private ArTransHeaderRepo arTransHeaderRepo;
        @Mock
        private ArTransDetailsRepo arTransDetailsRepo;
        @Mock
        private GlTransHeaderRepo glTransHeaderRepo;
        @Mock
        private GlTransDetailsRepo glTransDetailsRepo;
        @Mock
        private TreasuryHeaderRepo treasuryHeaderRepo;
        @Mock
        private TreasuryDetailsRepo treasuryDetailsRepo;
        @Mock
        private TransactionPaymentHistoryRepo transactionPaymentHistoryRepo;
        @Mock
        private BankTransactionLinker bankTransactionLinker;
        @Mock
        private EventPublish eventPublish;

        @InjectMocks
        private TreasuryPaymentService paymentService;

        @Test
        @DisplayName("markCanceled updates root payment status and links both directions")
        void markCanceled_linksBidirectionally() {
            TreasuryPayment root = TreasuryPayment.builder()
                    .id(100L)
                    .referenceTransaction("AP")
                    .referenceTransactionId(10L)
                    .cancelStatus(Constants.CANCEL_STATUS_NORMAL)
                    .build();
            TreasuryPayment cancel = TreasuryPayment.builder()
                    .id(200L)
                    .referenceTransaction("AP")
                    .referenceTransactionId(20L)
                    .cancelStatus(Constants.CANCEL_STATUS_OPEN)
                    .build();

            when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionAndReferenceTransactionId(CID, "AP", 10L))
                    .thenReturn(Optional.of(root));
            when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionAndReferenceTransactionId(CID, "AP", 20L))
                    .thenReturn(Optional.of(cancel));

            paymentService.markCanceled(CID, UID, "AP", 10L, 20L);

            assertEquals(Constants.CANCEL_STATUS_CANCEL, root.getCancelStatus());
            assertEquals(200L, root.getCancelFromId());
            assertEquals(100L, cancel.getCancelFromId());
            verify(treasuryPaymentRepo).save(cancel);
            verify(treasuryPaymentRepo).save(root);
        }

        @Test
        @DisplayName("delete DRAFT AP cancel voucher reopens blocked references before deleting")
        void delete_apCancelVoucher_reopensBlocks() {
            TreasuryPayment cancelPayment = TreasuryPayment.builder()
                    .id(200L)
                    .transactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v())
                    .cancelStatus(Constants.CANCEL_STATUS_OPEN)
                    .referenceTransaction("AP")
                    .referenceTransactionId(20L)
                    .build();
            ApTransDetails cancelDetail = new ApTransDetails();
            cancelDetail.setId(500L);
            cancelDetail.setReferenceItemId(50L);

            ApTransDetails refDetail = new ApTransDetails();
            refDetail.setId(50L);
            refDetail.setBlockStatus(Constants.BLOCK_STATUS_CLOSE);

            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 200L)).thenReturn(Optional.of(cancelPayment));
            when(apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatus(CID, 20L, Constants.ENTITY_ACTIVE))
                    .thenReturn(List.of(cancelDetail));
            when(apTransDetailsRepo.findByCompanyIdAndId(CID, 50L)).thenReturn(Optional.of(refDetail));
            when(arTransDetailsRepo.findByCompanyIdAndId(CID, 50L)).thenReturn(Optional.empty());

            paymentService.delete(CID, UID, 200L);

            assertEquals(Constants.BLOCK_STATUS_OPEN, refDetail.getBlockStatus());
            verify(apTransDetailsRepo).save(refDetail);
            verify(apTransHeaderRepo).deleteById(20L);
            verify(apTransDetailsRepo).deleteByApTransHeaderId(20L);
            verify(treasuryPaymentRepo).deleteById(200L);
            verify(bankTransactionLinker).unlink(CID, 200L);
        }

        @Test
        @DisplayName("delete DRAFT GL cancel voucher reverts root GL and root TreasuryPayment")
        void delete_glCancelVoucher_revertsRootCancelStatus() {
            TreasuryPayment cancelPayment = TreasuryPayment.builder()
                    .id(300L)
                    .transactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v())
                    .cancelStatus(Constants.CANCEL_STATUS_OPEN)
                    .cancelFromId(100L)
                    .referenceTransaction("GL")
                    .referenceTransactionId(30L)
                    .build();
            TreasuryPayment rootPayment = TreasuryPayment.builder()
                    .id(100L)
                    .cancelStatus(Constants.CANCEL_STATUS_CANCEL)
                    .cancelFromId(300L)
                    .build();
            GlTransHeader cancelGl = new GlTransHeader();
            cancelGl.setId(30L);
            cancelGl.setCancelFromId(10L);
            GlTransHeader rootGl = new GlTransHeader();
            rootGl.setId(10L);
            rootGl.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
            rootGl.setCancelFromId(30L);

            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 300L)).thenReturn(Optional.of(cancelPayment));
            when(glTransHeaderRepo.findByCompanyIdAndId(CID, 30L)).thenReturn(Optional.of(cancelGl));
            when(glTransHeaderRepo.findByCompanyIdAndId(CID, 10L)).thenReturn(Optional.of(rootGl));
            when(treasuryPaymentRepo.findByCompanyIdAndId(CID, 100L)).thenReturn(Optional.of(rootPayment));

            paymentService.delete(CID, UID, 300L);

            assertEquals(Constants.CANCEL_STATUS_NORMAL, rootGl.getCancelStatus());
            assertNull(rootGl.getCancelFromId());
            assertEquals(Constants.CANCEL_STATUS_NORMAL, rootPayment.getCancelStatus());
            assertNull(rootPayment.getCancelFromId());
            verify(glTransHeaderRepo).deleteById(30L);
            verify(glTransDetailsRepo).deleteByGlTransHeaderId(30L);
        }

        @Test
        void markCanceledByRootDocument_syncsLinkedTreasuryAndStandaloneRootHeadersOnly() {
            ApTransHeader linkedApRoot = new ApTransHeader();
            linkedApRoot.setId(10L);
            linkedApRoot.setCancelStatus(Constants.CANCEL_STATUS_NORMAL);

            ApTransHeader selfCancelAp = new ApTransHeader();
            selfCancelAp.setId(99L);
            selfCancelAp.setCancelStatus(Constants.CANCEL_STATUS_OPEN);

            ArTransHeader unlinkedArRoot = new ArTransHeader();
            unlinkedArRoot.setId(20L);
            unlinkedArRoot.setCancelStatus(Constants.CANCEL_STATUS_NORMAL);

            TreasuryPayment linkedRootPayment = TreasuryPayment.builder()
                    .id(100L)
                    .cancelStatus(Constants.CANCEL_STATUS_NORMAL)
                    .build();
            TreasuryPayment linkedCancelPayment = TreasuryPayment.builder()
                    .id(200L)
                    .cancelStatus(Constants.CANCEL_STATUS_OPEN)
                    .build();

            when(apTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodId(CID, "ROOT-01", 9L))
                    .thenReturn(List.of(linkedApRoot, selfCancelAp));
            when(arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodId(CID, "ROOT-01", 9L))
                    .thenReturn(List.of(unlinkedArRoot));
            when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionAndReferenceTransactionId(CID, "AP", 10L))
                    .thenReturn(Optional.of(linkedRootPayment));
            when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionAndReferenceTransactionId(CID, "AP", 99L))
                    .thenReturn(Optional.of(linkedCancelPayment));
            when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionAndReferenceTransactionId(CID, "AR", 20L))
                    .thenReturn(Optional.empty());

            paymentService.markCanceledByRootDocument(
                    CID, UID, 99L, "CAN-01", "ROOT-01", 9L, Constants.CANCEL_STATUS_OPEN);

            assertEquals(Constants.CANCEL_STATUS_CANCEL, linkedRootPayment.getCancelStatus());
            assertEquals(200L, linkedRootPayment.getCancelFromId());
            assertEquals(100L, linkedCancelPayment.getCancelFromId());
            assertEquals(Constants.CANCEL_STATUS_CANCEL, linkedApRoot.getCancelStatus());
            assertEquals("CAN-01", linkedApRoot.getRootDocumentNumber());
            verify(apTransHeaderRepo).save(linkedApRoot);

            assertEquals(Constants.CANCEL_STATUS_NORMAL, unlinkedArRoot.getCancelStatus());
            verify(arTransHeaderRepo, never()).save(any());
        }
    }
}
