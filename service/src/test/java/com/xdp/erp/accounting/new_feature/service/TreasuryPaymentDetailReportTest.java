package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.CustomerDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryCounterAccountRawDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDetailRawDTO;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryPaymentDetailReportRequest;
import com.xdp.erp.accounting.new_feature.dto.response.TreasuryPaymentDetailLineDTO;
import com.xdp.erp.accounting.new_feature.model.ErpContract;
import com.xdp.erp.accounting.new_feature.model.TreasuryDetails;
import com.xdp.erp.accounting.new_feature.model.TreasuryHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.service.ApTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.service.SupportService;
import com.xdp.erp.accounting.share.dto.VendorDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TreasuryPaymentDetailReportTest {

    private static final Long CID = 137L;
    private static final String UID = "tester";
    private static final Long CASH_ACC_ID = 1110L;
    private static final Long LOAN_ACC_ID = 3411L;
    private static final Long AP_ACC_ID = 3311L;
    private static final Instant FROM_DATE = Instant.parse("2026-11-01T00:00:00Z");
    private static final Instant TO_DATE = Instant.parse("2026-11-30T23:59:59Z");

    @Mock private CommonErrorLogService commonErrorLogService;
    @Mock private WorkflowService workflowService;
    @Mock private TreasuryTransactionService treasuryTransactionService;
    @Mock private TreasuryForecastService treasuryForecastService;
    @Mock private GlTransHeaderService glTransHeaderService;
    @Mock private ApTransHeaderService apTransHeaderService;
    @Mock private SupportService supportService;
    @Mock private ErpMdModuleService erpMdModuleService;
    @Mock private TreasuryPaymentService treasuryPaymentService;
    @Mock private AccountTreasuryHistoryService accountTreasuryHistoryService;
    @Mock private TreasuryHeaderRepo treasuryHeaderRepo;
    @Mock private TreasuryDetailsRepo treasuryDetailsRepo;
    @Mock private TreasuryForecastRepo treasuryForecastRepo;
    @Mock private CoElementRepo coElementRepo;
    @Mock private CoElementDetailRepo coElementDetailRepo;
    @Mock private TreasuryProfileRepo treasuryProfileRepo;
    @Mock private GlTransHeaderRepo glTransHeaderRepo;
    @Mock private TransactionPaymentHistoryRepo transactionPaymentHistoryRepo;
    @Mock private ErpReferenceRepo erpReferenceRepo;
    @Mock private TreasuryPaymentRepo treasuryPaymentRepo;
    @Mock private ErpContractRepo erpContractRepo;

    @InjectMocks
    private TreasuryHeaderService treasuryHeaderService;

    @BeforeEach
    void setUp() {
        ErpAccountDTO cashAcc = new ErpAccountDTO();
        cashAcc.setId(CASH_ACC_ID);
        cashAcc.setAccountCode("111");
        ErpAccountDTO loanAcc = new ErpAccountDTO();
        loanAcc.setId(LOAN_ACC_ID);
        loanAcc.setAccountCode("3411");
        ErpAccountDTO apAcc = new ErpAccountDTO();
        apAcc.setId(AP_ACC_ID);
        apAcc.setAccountCode("3311");

        when(erpMdModuleService.listAccountIds(CID, UID, String.valueOf(Constants.ACCOUNT_TYPE_CASH)))
                .thenReturn(List.of(cashAcc));
        when(erpMdModuleService.listAccountByIds(eq(CID), eq(UID), anySet()))
                .thenReturn(List.of(cashAcc, loanAcc, apAcc));
        when(accountTreasuryHistoryService.getOpeningBalance(eq(CID), eq(UID), anyLong(), anyLong(), any()))
                .thenReturn(new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
    }

    private TreasuryPaymentDetailReportRequest baseRequest(Set<Long> profileIds) {
        TreasuryPaymentDetailReportRequest req = new TreasuryPaymentDetailReportRequest();
        req.setFromDate(FROM_DATE);
        req.setToDate(TO_DATE);
        req.setTreasuryProfileIds(profileIds);
        return req;
    }

    private VendorDTO vendor(Long id, String code, String name) {
        return VendorDTO.builder().id(id).vendorCode(code).vendorName(name).build();
    }

    @Test
    void indirectDisbursement_methodA_excludesSummaryRowAndKeepsRecipientVendors() {
        Long profileId = 706121972758016L;
        Long headerId = 706516518592512L;
        Long disburseVendorId = 10L;
        Long recipient1Id = 11L;
        Long recipient2Id = 12L;

        // JPQL listPaymentDetailLines returns the 2 recipient vendor rows (3.0B + 0.1B)
        List<TreasuryPaymentDetailRawDTO> raw = List.of(
                new TreasuryPaymentDetailRawDTO(headerId, profileId, "HSV000022", "HD 001/GT", 0, null, null,
                        "PKT-202611-00000858", Instant.parse("2026-11-18T09:42:22Z"), 100L, CASH_ACC_ID,
                        Constants.TRANSACTION_RECORD_TYPE_DEBIT, new BigDecimal("3000000000"), "Đối tác / Đối tượng",
                        200L, null, disburseVendorId, null, recipient1Id),
                new TreasuryPaymentDetailRawDTO(headerId, profileId, "HSV000022", "HD 001/GT", 0, null, null,
                        "PKT-202611-00000858", Instant.parse("2026-11-18T09:42:22Z"), 100L, CASH_ACC_ID,
                        Constants.TRANSACTION_RECORD_TYPE_DEBIT, new BigDecimal("100000000"), "Đối tác / Đối tượng",
                        200L, null, disburseVendorId, null, recipient2Id)
        );
        when(treasuryHeaderRepo.listPaymentDetailLines(eq(CID), anyList(), anyList(), eq(FROM_DATE), eq(TO_DATE)))
                .thenReturn(raw);
        when(treasuryHeaderRepo.listCounterAccounts(List.of(headerId), List.of(CASH_ACC_ID)))
                .thenReturn(List.of(new TreasuryCounterAccountRawDTO(headerId, LOAN_ACC_ID)));

        ErpContract contract = ErpContract.builder().id(200L).companyId(CID).objectId(disburseVendorId).objectType("VENDOR").build();
        when(erpContractRepo.findAllById(any())).thenReturn(List.of(contract));
        when(erpMdModuleService.findByVendorIds(eq(CID), eq(UID), anySet()))
                .thenReturn(List.of(
                        vendor(disburseVendorId, "TM2303090347", "NCC Giai Ngan"),
                        vendor(recipient1Id, "0700253609", "Công ty CP nhựa Châu Âu"),
                        vendor(recipient2Id, "0106502680", "CÔNG TY CỔ PHẦN BAO BÌ THỦ ĐÔ")));

        TreasuryPayment payment = TreasuryPayment.builder()
                .id(706516520697856L).referenceTransaction("TREASURY_HEADER")
                .referenceTransactionId(headerId).treasuryType(4).build();
        payment.setStatus(Constants.ENTITY_ACTIVE);
        when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionIdIn(CID, List.of(headerId)))
                .thenReturn(List.of(payment));

        List<TreasuryPaymentDetailLineDTO> lines = treasuryHeaderService.paymentDetailReport(CID, UID, baseRequest(Set.of()));

        // 1 opening + 2 recipient rows + 1 period total + 1 closing = 5
        assertEquals(5, lines.size());
        TreasuryPaymentDetailLineDTO row1 = lines.get(1);
        TreasuryPaymentDetailLineDTO row2 = lines.get(2);
        TreasuryPaymentDetailLineDTO periodTotal = lines.get(3);

        assertEquals("0700253609", row1.getObjectCode());
        assertEquals("Công ty CP nhựa Châu Âu", row1.getObjectName());
        assertEquals(new BigDecimal("3000000000"), row1.getDebitAmount());
        assertEquals(706516520697856L, row1.getTreasuryPaymentId());
        assertEquals(4, row1.getTreasuryType());

        assertEquals("0106502680", row2.getObjectCode());
        assertEquals(new BigDecimal("100000000"), row2.getDebitAmount());

        assertEquals(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v(), periodTotal.getDescription());
        assertEquals(new BigDecimal("3100000000"), periodTotal.getDebitAmount());
    }

    @Test
    void legacyIndirectDisbursement_withoutDisbursementVendorId_isRetained() {
        Long profileId = 700099267793920L;
        Long headerId = 700103558853632L;
        Long recipientId = 700041123374080L;

        List<TreasuryPaymentDetailRawDTO> raw = List.of(
                new TreasuryPaymentDetailRawDTO(headerId, profileId, "HSV000019", "HSV 00067", 0, null, null,
                        "PKT-202610-00000152", Instant.parse("2026-10-31T06:39:33Z"), 99L, CASH_ACC_ID,
                        Constants.TRANSACTION_RECORD_TYPE_DEBIT, new BigDecimal("1000000000"), "Giải ngân cho NCC",
                        null, recipientId, null, null, recipientId)
        );
        when(treasuryHeaderRepo.listPaymentDetailLines(eq(CID), anyList(), anyList(), eq(FROM_DATE), eq(TO_DATE)))
                .thenReturn(raw);
        when(treasuryHeaderRepo.listCounterAccounts(anyList(), anyList())).thenReturn(Collections.emptyList());
        when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionIdIn(eq(CID), anyList()))
                .thenReturn(Collections.emptyList());
        when(erpMdModuleService.findByVendorIds(eq(CID), eq(UID), anySet()))
                .thenReturn(List.of(vendor(recipientId, "NCC01", "NCC Legacy")));

        List<TreasuryPaymentDetailLineDTO> lines = treasuryHeaderService.paymentDetailReport(CID, UID, baseRequest(Set.of()));

        assertEquals(4, lines.size());
        assertEquals("NCC01", lines.get(1).getObjectCode());
        assertEquals(new BigDecimal("1000000000"), lines.get(1).getDebitAmount());
        assertNull(lines.get(1).getTreasuryType());
    }

    @Test
    void directDisbursement_retainsSingleLineAndResolvesPartner() {
        Long profileId = 706159994955264L;
        Long headerId = 706160658138624L;
        Long vendorId = 700050390770688L;

        List<TreasuryPaymentDetailRawDTO> raw = List.of(
                new TreasuryPaymentDetailRawDTO(headerId, profileId, "HSV000024", "HD 001", 0, null, null,
                        "PKT-202611-00000854", Instant.parse("2026-11-17T09:33:21Z"), 100L, CASH_ACC_ID,
                        Constants.TRANSACTION_RECORD_TYPE_DEBIT, new BigDecimal("500000000"), "giải ngân",
                        null, vendorId, vendorId, null, vendorId)
        );
        when(treasuryHeaderRepo.listPaymentDetailLines(eq(CID), anyList(), anyList(), eq(FROM_DATE), eq(TO_DATE)))
                .thenReturn(raw);
        when(treasuryHeaderRepo.listCounterAccounts(anyList(), anyList())).thenReturn(Collections.emptyList());
        when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionIdIn(eq(CID), anyList()))
                .thenReturn(Collections.emptyList());
        when(erpMdModuleService.findByVendorIds(eq(CID), eq(UID), anySet()))
                .thenReturn(List.of(vendor(vendorId, "V01", "Ngân hàng A")));

        List<TreasuryPaymentDetailLineDTO> lines = treasuryHeaderService.paymentDetailReport(CID, UID, baseRequest(Set.of()));

        assertEquals(4, lines.size());
        assertEquals("V01", lines.get(1).getObjectCode());
        assertEquals(new BigDecimal("500000000"), lines.get(1).getDebitAmount());
    }

    @Test
    void paymentVoucherOnHsvV2_resolvesPartnerViaErpContractOrFallbackHeader() {
        Long profileContractId = 708883929447168L;
        Long profileFallbackId = 706122935862784L;
        Long contractId = 708883429571328L;
        Long headerContractPayId = 708960175226880L;
        Long headerFallbackPayId = 706140348659200L;
        Long vendorContractId = 666880282383872L;
        Long vendorFallbackId = 700050390770688L;

        List<TreasuryPaymentDetailRawDTO> raw = List.of(
                new TreasuryPaymentDetailRawDTO(headerFallbackPayId, profileFallbackId, "HSV000023", "HD 01", 0, null, null,
                        "PKT-202611-00000852", Instant.parse("2026-11-17T08:09:42Z"), 100L, CASH_ACC_ID,
                        Constants.TRANSACTION_RECORD_TYPE_CREDIT, new BigDecimal("20000000"), "Thanh toán gốc vay",
                        706121671025664L, null, null, null, null),
                new TreasuryPaymentDetailRawDTO(headerContractPayId, profileContractId, "HSV000027", "TEST-HDSD", 0, null, null,
                        "PKT-202611-00000890", Instant.parse("2026-11-25T07:25:51Z"), 100L, CASH_ACC_ID,
                        Constants.TRANSACTION_RECORD_TYPE_CREDIT, new BigDecimal("50000000"), "thanh toán khoản vay",
                        contractId, null, null, null, null)
        );
        when(treasuryHeaderRepo.listPaymentDetailLines(eq(CID), anyList(), anyList(), eq(FROM_DATE), eq(TO_DATE)))
                .thenReturn(raw);
        when(treasuryHeaderRepo.listCounterAccounts(anyList(), anyList()))
                .thenReturn(List.of(
                        new TreasuryCounterAccountRawDTO(headerFallbackPayId, AP_ACC_ID),
                        new TreasuryCounterAccountRawDTO(headerContractPayId, AP_ACC_ID)));

        ErpContract contract = ErpContract.builder().id(contractId).companyId(CID).objectId(vendorContractId).objectType("VENDOR").build();
        when(erpContractRepo.findAllById(any())).thenReturn(List.of(contract));
        when(treasuryHeaderRepo.findFallbackPartnerByProfileIds(eq(CID), anySet()))
                .thenReturn(List.<Object[]>of(new Object[]{profileFallbackId, vendorFallbackId, null}));
        when(erpMdModuleService.findByVendorIds(eq(CID), eq(UID), anySet()))
                .thenReturn(List.of(
                        vendor(vendorContractId, "BANK-CT", "Ngân hàng HĐ"),
                        vendor(vendorFallbackId, "BANK-FB", "NCC Giải ngân")));

        TreasuryPayment pay1 = TreasuryPayment.builder()
                .id(706140349027840L).referenceTransaction("TREASURY_HEADER")
                .referenceTransactionId(headerFallbackPayId).treasuryType(3).build();
        pay1.setStatus(Constants.ENTITY_ACTIVE);
        TreasuryPayment pay2 = TreasuryPayment.builder()
                .id(708960175837184L).referenceTransaction("TREASURY_HEADER")
                .referenceTransactionId(headerContractPayId).treasuryType(3).build();
        pay2.setStatus(Constants.ENTITY_ACTIVE);
        when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionIdIn(eq(CID), anyList()))
                .thenReturn(List.of(pay1, pay2));

        List<TreasuryPaymentDetailLineDTO> lines = treasuryHeaderService.paymentDetailReport(CID, UID, baseRequest(Set.of()));

        // HSV000023 (4 lines) + HSV000027 (4 lines)
        assertEquals(8, lines.size());
        assertEquals("BANK-FB", lines.get(1).getObjectCode());
        assertEquals(706140349027840L, lines.get(1).getTreasuryPaymentId());
        assertEquals(3, lines.get(1).getTreasuryType());

        assertEquals("BANK-CT", lines.get(5).getObjectCode());
        assertEquals(708960175837184L, lines.get(5).getTreasuryPaymentId());
        assertEquals(3, lines.get(5).getTreasuryType());
    }

    @Test
    void profileWithoutInPeriodVouchers_isExcludedFromReport() {
        Long profileId = 690151370004224L;
        when(treasuryHeaderRepo.listPaymentDetailLines(eq(CID), anyList(), anyList(), eq(FROM_DATE), eq(TO_DATE)))
                .thenReturn(Collections.emptyList());

        assertTrue(treasuryHeaderService.paymentDetailReport(CID, UID, baseRequest(Set.of())).isEmpty());
        assertTrue(treasuryHeaderService.paymentDetailReport(CID, UID, baseRequest(Set.of(profileId))).isEmpty());
        verifyNoInteractions(accountTreasuryHistoryService, treasuryProfileRepo);
    }

    @Test
    void filterByAccountIds_restrictsVoucherLinesAndOpeningBalance() {
        Long bankAccId = 1120L;
        ErpAccountDTO cashAcc = new ErpAccountDTO();
        cashAcc.setId(CASH_ACC_ID);
        cashAcc.setAccountCode("111");
        ErpAccountDTO bankAcc = new ErpAccountDTO();
        bankAcc.setId(bankAccId);
        bankAcc.setAccountCode("112");
        when(erpMdModuleService.listAccountIds(CID, UID, String.valueOf(Constants.ACCOUNT_TYPE_CASH)))
                .thenReturn(List.of(cashAcc, bankAcc));

        Long profileId = 706159994955264L;
        Long headerId = 706160658138624L;
        Long vendorId = 700050390770688L;
        List<TreasuryPaymentDetailRawDTO> raw = List.of(
                new TreasuryPaymentDetailRawDTO(headerId, profileId, "HSV000024", "HD 001", 0, null, null,
                        "PKT-202611-00000854", Instant.parse("2026-11-17T09:33:21Z"), 100L, CASH_ACC_ID,
                        Constants.TRANSACTION_RECORD_TYPE_DEBIT, new BigDecimal("500000000"), "giải ngân",
                        null, vendorId, vendorId, null, vendorId)
        );
        when(treasuryHeaderRepo.listPaymentDetailLines(eq(CID), anyList(), eq(List.of(CASH_ACC_ID)), eq(FROM_DATE), eq(TO_DATE)))
                .thenReturn(raw);
        when(treasuryHeaderRepo.listCounterAccounts(List.of(headerId), List.of(CASH_ACC_ID, bankAccId)))
                .thenReturn(List.of(new TreasuryCounterAccountRawDTO(headerId, LOAN_ACC_ID)));
        when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionIdIn(CID, List.of(headerId)))
                .thenReturn(Collections.emptyList());
        when(erpMdModuleService.findByVendorIds(eq(CID), eq(UID), anySet()))
                .thenReturn(List.of(vendor(vendorId, "V01", "Ngân hàng A")));

        TreasuryPaymentDetailReportRequest req = baseRequest(Set.of());
        req.setAccountIds(Set.of(CASH_ACC_ID));
        List<TreasuryPaymentDetailLineDTO> lines = treasuryHeaderService.paymentDetailReport(CID, UID, req);

        assertEquals(4, lines.size());
        assertEquals("111", lines.get(1).getAccountCode());
        assertEquals("3411", lines.get(1).getCounterAccountCode());
        verify(accountTreasuryHistoryService).getOpeningBalance(CID, UID, profileId, CASH_ACC_ID, FROM_DATE);
        verify(accountTreasuryHistoryService, never()).getOpeningBalance(CID, UID, profileId, bankAccId, FROM_DATE);

        TreasuryPaymentDetailReportRequest unmatchedReq = baseRequest(Set.of());
        unmatchedReq.setAccountIds(Set.of(999999L));
        assertTrue(treasuryHeaderService.paymentDetailReport(CID, UID, unmatchedReq).isEmpty());
    }

    @Test
    void filterByOffsetAccountIds_keepsOnlyMatchingCounterAccountVouchers() {
        Long profile1Id = 706122935862784L;
        Long profile2Id = 708883929447168L;
        Long header1Id = 706140348659200L;
        Long header2Id = 708960175226880L;
        Long vendorId = 700050390770688L;

        List<TreasuryPaymentDetailRawDTO> raw = List.of(
                new TreasuryPaymentDetailRawDTO(header1Id, profile1Id, "HSV000023", "HD 01", 0, null, null,
                        "PKT-202611-00000850", Instant.parse("2026-11-17T08:09:42Z"), 100L, CASH_ACC_ID,
                        Constants.TRANSACTION_RECORD_TYPE_DEBIT, new BigDecimal("200000000"), "Giải ngân",
                        null, vendorId, null, null, vendorId),
                new TreasuryPaymentDetailRawDTO(header2Id, profile2Id, "HSV000027", "HD 02", 0, null, null,
                        "PKT-202611-00000890", Instant.parse("2026-11-25T07:25:51Z"), 100L, CASH_ACC_ID,
                        Constants.TRANSACTION_RECORD_TYPE_CREDIT, new BigDecimal("50000000"), "Thanh toán gốc",
                        null, vendorId, null, null, vendorId)
        );
        when(treasuryHeaderRepo.listPaymentDetailLines(eq(CID), anyList(), anyList(), eq(FROM_DATE), eq(TO_DATE)))
                .thenReturn(raw);
        when(treasuryHeaderRepo.listCounterAccounts(List.of(header1Id, header2Id), List.of(CASH_ACC_ID)))
                .thenReturn(List.of(
                        new TreasuryCounterAccountRawDTO(header1Id, LOAN_ACC_ID),
                        new TreasuryCounterAccountRawDTO(header2Id, AP_ACC_ID)));
        when(treasuryPaymentRepo.findByCompanyIdAndReferenceTransactionIdIn(CID, List.of(header1Id)))
                .thenReturn(Collections.emptyList());
        when(erpMdModuleService.findByVendorIds(eq(CID), eq(UID), anySet()))
                .thenReturn(List.of(vendor(vendorId, "V01", "Ngân hàng A")));

        TreasuryPaymentDetailReportRequest req = baseRequest(Set.of());
        req.setOffsetAccountIds(Set.of(LOAN_ACC_ID));
        List<TreasuryPaymentDetailLineDTO> lines = treasuryHeaderService.paymentDetailReport(CID, UID, req);

        assertEquals(4, lines.size());
        assertEquals("HSV000023", lines.get(1).getTreasuryProfileCode());
        assertEquals("3411", lines.get(1).getCounterAccountCode());
    }

    @Test
    void updateAccountTreasuryHistory_doesNotDoubleCountIndirectDisbursement() {
        Long profileId = 706121972758016L;
        Long headerId = 706516518592512L;
        Long disburseVendorId = 10L;
        Long recipient1Id = 11L;
        Long recipient2Id = 12L;
        Instant postingDate = Instant.parse("2026-11-18T09:42:22Z");

        TreasuryHeader header = TreasuryHeader.builder()
                .id(headerId).companyId(CID).treasuryProfileId(profileId)
                .transDocType(3).disbursementVendorId(disburseVendorId)
                .postingDate(postingDate).build();

        List<TreasuryDetails> details = List.of(
                TreasuryDetails.builder().accountId(CASH_ACC_ID).recordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT)
                        .localAmount(new BigDecimal("3100000000")).vendorId(disburseVendorId).build(),
                TreasuryDetails.builder().accountId(LOAN_ACC_ID).recordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT)
                        .localAmount(new BigDecimal("-3100000000")).vendorId(disburseVendorId).build(),
                TreasuryDetails.builder().accountId(CASH_ACC_ID).recordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT)
                        .localAmount(new BigDecimal("3000000000")).vendorId(recipient1Id).build(),
                TreasuryDetails.builder().accountId(CASH_ACC_ID).recordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT)
                        .localAmount(new BigDecimal("100000000")).vendorId(recipient2Id).build()
        );

        treasuryHeaderService.updateAccountTreasuryHistory(CID, UID, header, details);

        ArgumentCaptor<BigDecimal> debitCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> creditCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(accountTreasuryHistoryService).upsert(
                eq(CID), eq(UID), eq(profileId), eq(CASH_ACC_ID), eq(postingDate),
                debitCaptor.capture(), creditCaptor.capture());
        assertEquals(0, new BigDecimal("3100000000").compareTo(debitCaptor.getValue()));
        assertEquals(0, BigDecimal.ZERO.compareTo(creditCaptor.getValue()));
    }
}
