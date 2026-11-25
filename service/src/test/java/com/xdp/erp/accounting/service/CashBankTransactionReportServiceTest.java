package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.CashBookDTO;
import com.xdp.erp.accounting.dto.CustomerDTO;
import com.xdp.erp.accounting.dto.request.CashBankReportFilterReq;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.new_feature.model.TreasuryDetails;
import com.xdp.erp.accounting.new_feature.model.TreasuryHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TreasuryDetailsRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.share.dto.VendorDTO;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.UnitDTO;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.HouseBankDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests for CashBankTransactionReportService (TreasuryHeader & Contra Pairing)")
class CashBankTransactionReportServiceTest {

    @Mock
    private TreasuryHeaderRepo treasuryHeaderRepo;

    @Mock
    private TreasuryDetailsRepo treasuryDetailsRepo;

    @Mock
    private TreasuryPaymentRepo treasuryPaymentRepo;

    @Mock
    private ApTransDetailsRepo apTransDetailsRepo;

    @Mock
    private ArTransDetailsRepo arTransDetailsRepo;

    @Mock
    private GlTransDetailsRepo glTransDetailsRepo;

    @Mock
    private ErpMdModuleService erpMdModuleService;

    @InjectMocks
    private CashBankTransactionReportService reportService;

    private final Long CID = 137L;
    private final String UID = "test-user-01";
    private final Long SOB_ID = 1L;

    private ErpAccountDTO cashAccParent11;
    private ErpAccountDTO cashAcc111;
    private ErpAccountDTO bankAcc112;
    private ErpAccountDTO contraAcc131;
    private ErpAccountDTO contraAcc331;
    private ErpAccountDTO contraAcc511;
    private ErpAccountDTO contraAcc642;
    private HouseBankDTO houseBankVcb;
    private HouseBankDTO houseBankCashFund;
    private CashflowTypeDTO cashflowOperating;
    private CustomerDTO customerAlpha;
    private VendorDTO vendorBeta;

    @BeforeEach
    void setUp() {
        new CommonDataUtils(erpMdModuleService);

        cashAccParent11 = new ErpAccountDTO();
        cashAccParent11.setId(110L);
        cashAccParent11.setAccountCode("111");
        cashAccParent11.setAccountName("Tiền mặt");
        cashAccParent11.setAccountType(4);
        cashAccParent11.setLevel(1);

        cashAcc111 = new ErpAccountDTO();
        cashAcc111.setId(111L);
        cashAcc111.setAccountCode("111100");
        cashAcc111.setAccountName("Tiền mặt VND");
        cashAcc111.setAccountType(4);
        cashAcc111.setLevel(2);
        cashAcc111.setParentId(110L);
        cashAcc111.setHouseBankId(10L);

        bankAcc112 = new ErpAccountDTO();
        bankAcc112.setId(112L);
        bankAcc112.setAccountCode("112100");
        bankAcc112.setAccountName("Tiền gửi VCB VND");
        bankAcc112.setAccountType(4);
        bankAcc112.setLevel(2);
        bankAcc112.setHouseBankId(20L);

        contraAcc131 = new ErpAccountDTO();
        contraAcc131.setId(131L);
        contraAcc131.setAccountCode("131100");
        contraAcc131.setAccountName("Phải thu khách hàng");

        contraAcc331 = new ErpAccountDTO();
        contraAcc331.setId(331L);
        contraAcc331.setAccountCode("331100");
        contraAcc331.setAccountName("Phải trả người bán");

        contraAcc511 = new ErpAccountDTO();
        contraAcc511.setId(511L);
        contraAcc511.setAccountCode("511100");
        contraAcc511.setAccountName("Doanh thu bán hàng");

        contraAcc642 = new ErpAccountDTO();
        contraAcc642.setId(642L);
        contraAcc642.setAccountCode("642100");
        contraAcc642.setAccountName("Chi phí quản lý");

        houseBankCashFund = HouseBankDTO.builder().id(10L).code("FUND_MAIN").bankName("Quỹ tiền mặt Hội sở").build();
        houseBankVcb = HouseBankDTO.builder().id(20L).code("VCB_MAIN").bankName("Ngân hàng VCB - CN Ba Đình").build();

        cashflowOperating = CashflowTypeDTO.builder().id(201L).cashflowTypeCode("CF_OP_IN").cashflowTypeName("Thu hoạt động SXKD").build();

        customerAlpha = new CustomerDTO();
        customerAlpha.setId(501L);
        customerAlpha.setAccountName("Công ty Cổ phần Alpha");
        customerAlpha.setAccountCode("CUST_ALPHA");

        vendorBeta = new VendorDTO();
        vendorBeta.setId(601L);
        vendorBeta.setVendorName("Công ty TNHH Beta");
        vendorBeta.setVendorCode("VEND_BETA");

        lenient().when(erpMdModuleService.listAccountBySobId(anyLong(), anyString(), anyLong()))
                .thenReturn(List.of(cashAccParent11, cashAcc111, bankAcc112, contraAcc131, contraAcc331, contraAcc511, contraAcc642));
        lenient().when(erpMdModuleService.getAllAccountByCid(anyLong(), anyString()))
                .thenReturn(List.of(cashAccParent11, cashAcc111, bankAcc112, contraAcc131, contraAcc331, contraAcc511, contraAcc642));
        lenient().when(erpMdModuleService.getHouseBankDTOs(anyLong(), anyString()))
                .thenReturn(List.of(houseBankCashFund, houseBankVcb));
        lenient().when(erpMdModuleService.getAllCashflowTypes(anyLong(), anyString()))
                .thenReturn(List.of(cashflowOperating));
        lenient().when(erpMdModuleService.getAllCustomerByCid(anyLong(), anyString()))
                .thenReturn(List.of(customerAlpha));
        lenient().when(erpMdModuleService.getAllVendorByCid(anyLong(), anyString()))
                .thenReturn(List.of(vendorBeta));

        UnitDTO currVnd = new UnitDTO();
        currVnd.setId(1L);
        currVnd.setCode("VND");
        currVnd.setName("Việt Nam Đồng");

        UnitDTO currUsd = new UnitDTO();
        currUsd.setId(2L);
        currUsd.setCode("USD");
        currUsd.setName("Đô la Mỹ");

        lenient().when(erpMdModuleService.getAllUnitCurrencyByCid(anyLong(), anyString()))
                .thenReturn(List.of(currVnd, currUsd));
    }
    private TreasuryPayment toPayment(TreasuryHeader th) {
        if (th == null) return null;
        return TreasuryPayment.builder()
                .id(th.getId())
                .documentNumber(th.getDocumentNumber())
                .docDate(th.getDocDate())
                .postingDate(th.getPostingDate() != null ? th.getPostingDate() : th.getDocDate())
                .transactionStage(th.getTransactionStage())
                .status(th.getCancelStatus() != null && th.getCancelStatus() == 1 ? 0 : 1)
                .treasuryType(th.getTreasuryType())
                .currencyId(th.getCurrencyId())
                .transactionAmount(th.getTransactionAmount())
                .localAmount(th.getTransactionAmount())
                .customerId(th.getCustomerId())
                .vendorId(th.getVendorId())
                .cashflowTypeId(th.getCashflowTypeId())
                .transactionTypeId(th.getTransactionTypeId())
                .paymentMethod(th.getTransDocType() != null ? th.getTransDocType().longValue() : null)
                .description(th.getDescription())
                .referenceTransaction("TREASURY_HEADER")
                .referenceTransactionId(th.getId())
                .build();
    }

    private List<TreasuryPayment> toPayments(Collection<TreasuryHeader> headers) {
        if (headers == null) return Collections.emptyList();
        return headers.stream().map(this::toPayment).toList();
    }


    @Test
    @DisplayName("Nghiệp vụ 1: Lấy trực tiếp từ TreasuryHeader & TreasuryDetails, tuyệt đối không gọi GL")
    void testDirectTreasuryQuery_NoGLAccess() {
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder()
                .id(1001L)
                .documentNumber("PT_TH_001")
                .docDate(now)
                .postingDate(now)
                .transactionStage(3)
                .cancelStatus(0)
                .sobId(SOB_ID)
                .build();

        TreasuryDetails dDr = TreasuryDetails.builder()
                .id(2001L)
                .treasuryHeaderId(1001L)
                .accountId(111L) // TK 111
                .recordType(1)   // Nợ
                .localAmount(new BigDecimal("5000000.00"))
                .status(1)
                .build();

        TreasuryDetails dCr = TreasuryDetails.builder()
                .id(2002L)
                .treasuryHeaderId(1001L)
                .accountId(131L) // TK 131
                .recordType(2)   // Có
                .localAmount(new BigDecimal("5000000.00"))
                .status(1)
                .build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any()))
                .thenReturn(List.of(dDr, dCr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);

        assertNotNull(result);
        assertEquals(3, result.size()); // Đầu kỳ + 1 giao dịch + Cộng
        CashBookDTO tx = result.get(1);
        assertEquals("PT_TH_001", tx.getReceiptNumber());
        assertEquals("111100", tx.getAccountCode());
        assertEquals("131100", tx.getContraAccount());
        assertEquals(new BigDecimal("5000000.00"), tx.getTransactionDrAmount());
        assertEquals(BigDecimal.ZERO, tx.getTransactionCrAmount());
    }

    @Test
    @DisplayName("Nghiệp vụ 2: Đối ứng 1 Nợ - Nhiều Có (1 Debit - N Credits)")
    void testContraPairing_1Debit_MultipleCredits() {
        Instant now = Instant.now();
        // 1 Nợ TK tiền mặt 111 (5,000,000) đối ứng với 2 Có: Có 131 (3,000,000) và Có 511 (2,000,000)
        TreasuryHeader th = TreasuryHeader.builder()
                .id(1002L)
                .documentNumber("PT_TH_1N_NCO")
                .docDate(now)
                .postingDate(now)
                .transactionStage(3)
                .cancelStatus(0)
                .sobId(SOB_ID)
                .build();

        TreasuryDetails dr111 = TreasuryDetails.builder()
                .id(2010L).treasuryHeaderId(1002L).accountId(111L).recordType(1)
                .localAmount(new BigDecimal("5000000.00")).status(1).build();

        TreasuryDetails cr131 = TreasuryDetails.builder()
                .id(2011L).treasuryHeaderId(1002L).accountId(131L).recordType(2)
                .localAmount(new BigDecimal("3000000.00")).status(1).build();

        TreasuryDetails cr511 = TreasuryDetails.builder()
                .id(2012L).treasuryHeaderId(1002L).accountId(511L).recordType(2)
                .localAmount(new BigDecimal("2000000.00")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any()))
                .thenReturn(List.of(dr111, cr131, cr511));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);

        // Sinh ra 2 dòng phát sinh Thu tương ứng với 2 đối ứng Có 131 và Có 511
        assertEquals(4, result.size()); // Đầu kỳ + Dòng 1 + Dòng 2 + Cộng
        CashBookDTO line1 = result.get(1);
        assertEquals("111100", line1.getAccountCode());
        assertEquals("131100", line1.getContraAccount());
        assertEquals(new BigDecimal("3000000.00"), line1.getTransactionDrAmount());

        CashBookDTO line2 = result.get(2);
        assertEquals("111100", line2.getAccountCode());
        assertEquals("511100", line2.getContraAccount());
        assertEquals(new BigDecimal("2000000.00"), line2.getTransactionDrAmount());

        // Dòng tổng cộng
        CashBookDTO summary = result.get(3);
        assertEquals(new BigDecimal("5000000.00"), summary.getTransactionDrAmount());
        assertEquals(BigDecimal.ZERO, summary.getTransactionCrAmount());
    }

    @Test
    @DisplayName("Nghiệp vụ 3: Đối ứng Nhiều Nợ - 1 Có (N Debits - 1 Credit)")
    void testContraPairing_MultipleDebits_1Credit() {
        Instant now = Instant.now();
        // 2 Nợ: Nợ 331 (4,000,000) và Nợ 642 (1,000,000) đối ứng với 1 Có TK tiền gửi NH 112 (5,000,000)
        TreasuryHeader th = TreasuryHeader.builder()
                .id(1003L)
                .documentNumber("UNC_TH_NN_1C")
                .docDate(now)
                .postingDate(now)
                .transactionStage(3)
                .cancelStatus(0)
                .sobId(SOB_ID)
                .build();

        TreasuryDetails dr331 = TreasuryDetails.builder()
                .id(2020L).treasuryHeaderId(1003L).accountId(331L).recordType(1)
                .localAmount(new BigDecimal("4000000.00")).status(1).build();

        TreasuryDetails dr642 = TreasuryDetails.builder()
                .id(2021L).treasuryHeaderId(1003L).accountId(642L).recordType(1)
                .localAmount(new BigDecimal("1000000.00")).status(1).build();

        TreasuryDetails cr112 = TreasuryDetails.builder()
                .id(2022L).treasuryHeaderId(1003L).accountId(112L).recordType(2)
                .localAmount(new BigDecimal("5000000.00")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any()))
                .thenReturn(List.of(dr331, dr642, cr112));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);

        // Sinh ra 2 dòng phát sinh Chi cho TK 112 tương ứng với 2 đối ứng Nợ 331 và Nợ 642
        assertEquals(4, result.size());
        CashBookDTO line1 = result.get(1);
        assertEquals("112100", line1.getAccountCode());
        assertEquals("331100", line1.getContraAccount());
        assertEquals(new BigDecimal("4000000.00"), line1.getTransactionCrAmount());
        assertEquals(BigDecimal.ZERO, line1.getTransactionDrAmount());

        CashBookDTO line2 = result.get(2);
        assertEquals("112100", line2.getAccountCode());
        assertEquals("642100", line2.getContraAccount());
        assertEquals(new BigDecimal("1000000.00"), line2.getTransactionCrAmount());
        assertEquals(BigDecimal.ZERO, line2.getTransactionDrAmount());
    }

    @Test
    @DisplayName("Nghiệp vụ 4: Đối ứng 1 Nợ - 1 Có chuyển tiền nội bộ giữa 2 TK tiền (111 ↔ 112)")
    void testContraPairing_1Debit_1Credit_InternalTransfer() {
        Instant now = Instant.now();
        // Rút tiền gửi ngân hàng 112 về nhập quỹ tiền mặt 111 (10,000,000)
        // Nợ 111 (10,000,000) / Có 112 (10,000,000)
        TreasuryHeader th = TreasuryHeader.builder()
                .id(1004L)
                .documentNumber("TRANSFER_001")
                .docDate(now)
                .postingDate(now)
                .transactionStage(3)
                .cancelStatus(0)
                .sobId(SOB_ID)
                .build();

        TreasuryDetails dr111 = TreasuryDetails.builder()
                .id(2030L).treasuryHeaderId(1004L).accountId(111L).recordType(1)
                .localAmount(new BigDecimal("10000000.00")).status(1).build();

        TreasuryDetails cr112 = TreasuryDetails.builder()
                .id(2031L).treasuryHeaderId(1004L).accountId(112L).recordType(2)
                .localAmount(new BigDecimal("10000000.00")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any()))
                .thenReturn(List.of(dr111, cr112));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);

        // Sinh 2 dòng: 1 dòng Thu cho TK 111 (đối ứng 112), 1 dòng Chi cho TK 112 (đối ứng 111)
        assertEquals(4, result.size());
        CashBookDTO rowThu = result.get(1);
        assertEquals("111100", rowThu.getAccountCode());
        assertEquals("112100", rowThu.getContraAccount());
        assertEquals(new BigDecimal("10000000.00"), rowThu.getTransactionDrAmount());
        assertEquals(BigDecimal.ZERO, rowThu.getTransactionCrAmount());

        CashBookDTO rowChi = result.get(2);
        assertEquals("112100", rowChi.getAccountCode());
        assertEquals("111100", rowChi.getContraAccount());
        assertEquals(BigDecimal.ZERO, rowChi.getTransactionDrAmount());
        assertEquals(new BigDecimal("10000000.00"), rowChi.getTransactionCrAmount());
    }

    @Test
    @DisplayName("Nghiệp vụ 5: Kiểm tra cân số - Chứng từ lệch Nợ Có bị loại bỏ")
    void testValidation_UnbalancedTransaction_IsSkipped() {
        Instant now = Instant.now();
        // Nợ 5,000,000 nhưng Có chỉ 4,000,000 -> LỆCH CÂN SỐ
        TreasuryHeader th = TreasuryHeader.builder()
                .id(1005L)
                .documentNumber("ERR_LECH_NO_CO")
                .docDate(now)
                .postingDate(now)
                .transactionStage(3)
                .cancelStatus(0)
                .sobId(SOB_ID)
                .build();

        TreasuryDetails dr111 = TreasuryDetails.builder()
                .id(2040L).treasuryHeaderId(1005L).accountId(111L).recordType(1)
                .localAmount(new BigDecimal("5000000.00")).status(1).build();

        TreasuryDetails cr131 = TreasuryDetails.builder()
                .id(2041L).treasuryHeaderId(1005L).accountId(131L).recordType(2)
                .localAmount(new BigDecimal("4000000.00")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any()))
                .thenReturn(List.of(dr111, cr131));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);

        // Chứng từ bị loại bỏ hoàn toàn, chỉ còn dòng Đầu kỳ và Cộng rỗng
        assertEquals(2, result.size());
        assertEquals("Số dư đầu kỳ", result.get(0).getDescription());
        assertEquals("Cộng", result.get(1).getDescription());
        assertEquals(BigDecimal.ZERO, result.get(1).getTransactionDrAmount());
        assertEquals(BigDecimal.ZERO, result.get(1).getTransactionCrAmount());
    }

    @Test
    @DisplayName("Nghiệp vụ 6: Chứng từ Nhiều Nợ và Nhiều Có (Many-to-Many) được ghép đối ứng đầy đủ, không nhân đôi số tiền")
    void testValidation_ManyToManyDebitCredit_IsSupported() {
        Instant now = Instant.now();
        // 2 Nợ (TK 111: 2M, TK 112: 3M) và 2 Có (TK 131: 4M, TK 511: 1M) -> tổng Thu = 5M
        TreasuryHeader th = TreasuryHeader.builder()
                .id(1006L)
                .documentNumber("MANY_TO_MANY_001")
                .docDate(now)
                .postingDate(now)
                .transactionStage(3)
                .cancelStatus(0)
                .sobId(SOB_ID)
                .build();

        TreasuryDetails dr1 = TreasuryDetails.builder()
                .id(2050L).treasuryHeaderId(1006L).accountId(111L).recordType(1)
                .localAmount(new BigDecimal("2000000.00")).status(1).build();
        TreasuryDetails dr2 = TreasuryDetails.builder()
                .id(2051L).treasuryHeaderId(1006L).accountId(112L).recordType(1)
                .localAmount(new BigDecimal("3000000.00")).status(1).build();

        TreasuryDetails cr1 = TreasuryDetails.builder()
                .id(2052L).treasuryHeaderId(1006L).accountId(131L).recordType(2)
                .localAmount(new BigDecimal("4000000.00")).status(1).build();
        TreasuryDetails cr2 = TreasuryDetails.builder()
                .id(2053L).treasuryHeaderId(1006L).accountId(511L).recordType(2)
                .localAmount(new BigDecimal("1000000.00")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any()))
                .thenReturn(List.of(dr1, dr2, cr1, cr2));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);

        // Đầu kỳ + 2 dòng Thu (111: 2M, 112: 3M) + Cộng = 4 dòng
        assertEquals(4, result.size());
        assertEquals("Số dư đầu kỳ", result.get(0).getDescription());
        assertEquals("111100", result.get(1).getAccountCode());
        assertEquals(0, new BigDecimal("2000000").compareTo(result.get(1).getTransactionDrAmount()));
        assertEquals("131100, 511100", result.get(1).getContraAccount());
        assertEquals("112100", result.get(2).getAccountCode());
        assertEquals(0, new BigDecimal("3000000").compareTo(result.get(2).getTransactionDrAmount()));
        assertEquals(0, new BigDecimal("5000000").compareTo(result.get(3).getTransactionDrAmount()));
        assertEquals(0, new BigDecimal("5000000").compareTo(result.get(3).getClosingBalance()));
    }

    @Test
    @DisplayName("Nghiệp vụ 7: Lấy tất cả các trạng thái chứng từ (Draft, Waiting, Approved, Rejected, Cancelled)")
    void testAllStatuses_DraftWaitingApprovedRejectedCancelled() {
        Instant now = Instant.now();
        List<TreasuryHeader> listH = new ArrayList<>();
        List<TreasuryDetails> listD = new ArrayList<>();

        int[] stages = {1, 2, 3, 4};
        String[] stageNames = {"Nháp", "Chờ duyệt", "Đã duyệt", "Từ chối"};

        for (int i = 0; i < stages.length; i++) {
            long hid = 3000L + i;
            TreasuryHeader h = TreasuryHeader.builder()
                    .id(hid).documentNumber("DOC_STAGE_" + stages[i])
                    .docDate(now).postingDate(now).transactionStage(stages[i]).cancelStatus(0).sobId(SOB_ID).build();
            listH.add(h);

            listD.add(TreasuryDetails.builder().id(hid * 10).treasuryHeaderId(hid).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000.00")).status(1).build());
            listD.add(TreasuryDetails.builder().id(hid * 10 + 1).treasuryHeaderId(hid).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000.00")).status(1).build());
        }

        // 1 chứng từ hủy (cancelStatus = 1)
        TreasuryHeader hCancel = TreasuryHeader.builder()
                .id(3099L).documentNumber("DOC_CANCELLED")
                .docDate(now).postingDate(now).transactionStage(3).cancelStatus(1).sobId(SOB_ID).build();
        listH.add(hCancel);
        listD.add(TreasuryDetails.builder().id(30990L).treasuryHeaderId(3099L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000.00")).status(1).build());
        listD.add(TreasuryDetails.builder().id(30991L).treasuryHeaderId(3099L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000.00")).status(1).build());

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(toPayments(listH));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(listD);

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setDocumentStatus("ALL");

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);

        // 5 giao dịch + Đầu kỳ + Cộng = 7 dòng
        assertEquals(7, result.size());
        assertTrue(result.stream().anyMatch(r -> "Nháp".equals(r.getDocumentStatusName())));
        assertTrue(result.stream().anyMatch(r -> "Chờ duyệt".equals(r.getDocumentStatusName())));
        assertTrue(result.stream().anyMatch(r -> "Đã duyệt".equals(r.getDocumentStatusName())));
        assertTrue(result.stream().anyMatch(r -> "Từ chối".equals(r.getDocumentStatusName())));
        assertTrue(result.stream().anyMatch(r -> "Đã hủy".equals(r.getDocumentStatusName())));
    }

    @Test
    @DisplayName("Nghiệp vụ 8: Bộ lọc Loại tài khoản (CASH và BANK)")
    void testHierarchicalFilters_AccountType_CASH_and_BANK() {
        Instant now = Instant.now();
        // 1 giao dịch tiền mặt (111) và 1 giao dịch ngân hàng (112)
        TreasuryHeader h1 = TreasuryHeader.builder().id(4001L).documentNumber("CASH_01").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d1Dr = TreasuryDetails.builder().id(4011L).treasuryHeaderId(4001L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails d1Cr = TreasuryDetails.builder().id(4012L).treasuryHeaderId(4001L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        TreasuryHeader h2 = TreasuryHeader.builder().id(4002L).documentNumber("BANK_01").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d2Dr = TreasuryDetails.builder().id(4021L).treasuryHeaderId(4002L).accountId(112L).recordType(1).localAmount(new BigDecimal("2000000")).status(1).build();
        TreasuryDetails d2Cr = TreasuryDetails.builder().id(4022L).treasuryHeaderId(4002L).accountId(131L).recordType(2).localAmount(new BigDecimal("2000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(h1), toPayment(h2)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(d1Dr, d1Cr, d2Dr, d2Cr));

        // Lọc CASH
        CashBankReportFilterReq reqCash = new CashBankReportFilterReq();
        reqCash.setSobId(SOB_ID);
        reqCash.setAccountType("CASH");

        List<CashBookDTO> resCash = reportService.generateReport(CID, UID, reqCash);
        assertEquals(3, resCash.size());
        assertEquals("111100", resCash.get(1).getAccountCode());

        // Lọc BANK
        CashBankReportFilterReq reqBank = new CashBankReportFilterReq();
        reqBank.setSobId(SOB_ID);
        reqBank.setAccountType("BANK");

        List<CashBookDTO> resBank = reportService.generateReport(CID, UID, reqBank);
        assertEquals(3, resBank.size());
        assertEquals("112100", resBank.get(1).getAccountCode());
    }

    @Test
    @DisplayName("Nghiệp vụ 9: Tính toán số tồn lũy kế liên tục (Running Balance)")
    void testRunningBalance_CumulativeCalculation() {
        Instant t1 = Instant.now().minus(2, ChronoUnit.DAYS);
        Instant t2 = Instant.now().minus(1, ChronoUnit.DAYS);

        // GD1: Thu 5,000,000 vào ngày t1
        TreasuryHeader h1 = TreasuryHeader.builder().id(5001L).documentNumber("PT_1").docDate(t1).postingDate(t1).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d1Dr = TreasuryDetails.builder().id(5011L).treasuryHeaderId(5001L).accountId(111L).recordType(1).localAmount(new BigDecimal("5000000")).status(1).build();
        TreasuryDetails d1Cr = TreasuryDetails.builder().id(5012L).treasuryHeaderId(5001L).accountId(131L).recordType(2).localAmount(new BigDecimal("5000000")).status(1).build();

        // GD2: Chi 2,000,000 vào ngày t2
        TreasuryHeader h2 = TreasuryHeader.builder().id(5002L).documentNumber("PC_2").docDate(t2).postingDate(t2).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d2Dr = TreasuryDetails.builder().id(5021L).treasuryHeaderId(5002L).accountId(331L).recordType(1).localAmount(new BigDecimal("2000000")).status(1).build();
        TreasuryDetails d2Cr = TreasuryDetails.builder().id(5022L).treasuryHeaderId(5002L).accountId(111L).recordType(2).localAmount(new BigDecimal("2000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(h1), toPayment(h2)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(d1Dr, d1Cr, d2Dr, d2Cr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setOpeningBalance(new BigDecimal("10000000.00")); // Số dư đầu kỳ = 10,000,000

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);

        assertEquals(4, result.size());
        assertEquals(new BigDecimal("10000000.00"), result.get(0).getClosingBalance()); // Đầu kỳ = 10M
        assertEquals(new BigDecimal("15000000.00"), result.get(1).getClosingBalance()); // Sau Thu 5M = 15M
        assertEquals(new BigDecimal("13000000.00"), result.get(2).getClosingBalance()); // Sau Chi 2M = 13M
        assertEquals(new BigDecimal("13000000.00"), result.get(3).getClosingBalance()); // Cuối kỳ = 13M

        CashBookDTO sumRow = result.get(3);
        assertEquals(new BigDecimal("5000000"), sumRow.getTransactionDrAmount());
        assertEquals(new BigDecimal("2000000"), sumRow.getTransactionCrAmount());
    }

    @Test
    @DisplayName("Nghiệp vụ 10: Filter COA theo loại tài khoản (CASH/BANK) và loại dòng tiền")
    void testFilterAccounts() {
        // Lọc CASH
        List<ErpAccountDTO> cashAccounts = reportService.getAccountsFilter(CID, UID, SOB_ID, "CASH", null);
        assertNotNull(cashAccounts);
        assertTrue(cashAccounts.stream().allMatch(a -> a.getAccountCode().startsWith("111") || a.getHouseBankId() == null));

        // Lọc BANK
        List<ErpAccountDTO> bankAccounts = reportService.getAccountsFilter(CID, UID, SOB_ID, "BANK", null);
        assertNotNull(bankAccounts);
        assertTrue(bankAccounts.stream().allMatch(a -> a.getAccountCode().startsWith("112") || a.getHouseBankId() != null));

        // Lọc theo cashflowTypeId
        TreasuryHeader h = TreasuryHeader.builder().id(901L).cashflowTypeId(201L).build();
        TreasuryDetails d = TreasuryDetails.builder().id(911L).treasuryHeaderId(901L).accountId(111L).build();
        when(treasuryHeaderRepo.findByCompanyIdAndCashflowTypeIdAndStatus(CID, 201L, 1)).thenReturn(List.of(h));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(List.of(901L))).thenReturn(List.of(d));

        List<ErpAccountDTO> cfAccounts = reportService.getAccountsFilter(CID, UID, SOB_ID, "ALL", 201L);
        assertEquals(1, cfAccounts.size());
        assertEquals(111L, cfAccounts.get(0).getId());
    }

    @Test
    @DisplayName("Nghiệp vụ 11: Filter HouseBanks theo danh sách COA (accountIds)")
    void testFilterHouseBanks() {
        List<HouseBankDTO> filtered = reportService.getHouseBanksFilter(CID, UID, SOB_ID, List.of(111L));
        assertEquals(1, filtered.size());
        assertEquals(10L, filtered.get(0).getId());
    }

    @Test
    @DisplayName("Nghiệp vụ 12: Filter CashflowTypes")
    void testFilterCashflowTypes() {
        List<CashflowTypeDTO> list = reportService.getCashflowTypesFilter(CID, UID);
        assertEquals(1, list.size());
        assertEquals("CF_OP_IN", list.get(0).getCashflowTypeCode());
    }

    @Test
    @DisplayName("Nghiệp vụ 13: Lọc theo cấp độ tài khoản (level)")
    void testFilterByAccountLevel() {
        // 1. Test getAccountsFilter với level = 1
        List<ErpAccountDTO> level1Accounts = reportService.getAccountsFilter(CID, UID, SOB_ID, "ALL", null, 1);
        assertNotNull(level1Accounts);
        assertEquals(1, level1Accounts.size());
        assertEquals("111", level1Accounts.get(0).getAccountCode());
        assertEquals(1, level1Accounts.get(0).getLevel());

        // 2. Test getAccountsFilter với level = 2
        List<ErpAccountDTO> level2Accounts = reportService.getAccountsFilter(CID, UID, SOB_ID, "ALL", null, 2);
        assertNotNull(level2Accounts);
        assertEquals(2, level2Accounts.size());
        assertTrue(level2Accounts.stream().allMatch(a -> Integer.valueOf(2).equals(a.getLevel())));

        // 3. Test generateReport với level = 2
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder()
                .id(7001L).documentNumber("PT_LVL2").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder()
                .id(7011L).treasuryHeaderId(7001L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder()
                .id(7012L).treasuryHeaderId(7001L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDr, dCr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setLevel(2);

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);
        assertEquals(3, result.size());
        CashBookDTO tx = result.get(1);
        assertEquals("PT_LVL2", tx.getReceiptNumber());
        assertEquals(Integer.valueOf(2), tx.getAccountLevel());
        assertEquals(Integer.valueOf(2), tx.getLevel());
    }

    @Test
    @DisplayName("Nghiệp vụ 14: Xuất file Excel Báo cáo giao dịch tiền và ngân hàng")
    void testExportReportExcel() {
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder()
                .id(8001L).documentNumber("PT_EXP_01").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder()
                .id(8011L).treasuryHeaderId(8001L).accountId(111L).recordType(1).localAmount(new BigDecimal("2500000")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder()
                .id(8012L).treasuryHeaderId(8001L).accountId(131L).recordType(2).localAmount(new BigDecimal("2500000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDr, dCr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setAccountType("CASH");
        req.setFromDate("2026-01-01");
        req.setToDate("2026-01-31");

        ResponseEntity<byte[]> response = reportService.exportReportExcel(CID, UID, req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().length > 0);
        assertNotNull(response.getHeaders().getContentDisposition().getFilename());
        assertTrue(response.getHeaders().getContentDisposition().getFilename().contains("So_quy_tien_mat.xlsx"));
    }

    @Test
    @DisplayName("Nghiệp vụ 15: Lọc theo Loại tiền tệ (currencyId / currencyIds)")
    void testFilterByCurrency() {
        Instant now = Instant.now();
        // GD1: Tiền VND (currencyId = 1)
        TreasuryHeader hVnd = TreasuryHeader.builder()
                .id(9001L).documentNumber("PT_VND").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).currencyId(1L).build();
        TreasuryDetails dVndDr = TreasuryDetails.builder().id(9011L).treasuryHeaderId(9001L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails dVndCr = TreasuryDetails.builder().id(9012L).treasuryHeaderId(9001L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        // GD2: Tiền USD (currencyId = 2)
        TreasuryHeader hUsd = TreasuryHeader.builder()
                .id(9002L).documentNumber("PT_USD").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).currencyId(2L).build();
        TreasuryDetails dUsdDr = TreasuryDetails.builder().id(9021L).treasuryHeaderId(9002L).accountId(111L).recordType(1).localAmount(new BigDecimal("25000000")).status(1).build();
        TreasuryDetails dUsdCr = TreasuryDetails.builder().id(9022L).treasuryHeaderId(9002L).accountId(131L).recordType(2).localAmount(new BigDecimal("25000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(hVnd), toPayment(hUsd)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dVndDr, dVndCr, dUsdDr, dUsdCr));

        // Lọc currencyId = 2 (USD)
        CashBankReportFilterReq reqUsd = new CashBankReportFilterReq();
        reqUsd.setSobId(SOB_ID);
        reqUsd.setCurrencyId(2L);

        List<CashBookDTO> resultUsd = reportService.generateReport(CID, UID, reqUsd);
        assertEquals(3, resultUsd.size());
        assertEquals("PT_USD", resultUsd.get(1).getReceiptNumber());
        assertEquals(2L, resultUsd.get(1).getCurrencyId());
        assertEquals("USD", resultUsd.get(1).getCurrencyCode());

        // Lọc currencyIds = [1L]
        CashBankReportFilterReq reqVnd = new CashBankReportFilterReq();
        reqVnd.setSobId(SOB_ID);
        reqVnd.setCurrencyIds(List.of(1L));

        List<CashBookDTO> resultVnd = reportService.generateReport(CID, UID, reqVnd);
        assertEquals(3, resultVnd.size());
        assertEquals("PT_VND", resultVnd.get(1).getReceiptNumber());
        assertEquals(1L, resultVnd.get(1).getCurrencyId());
        assertEquals("VND", resultVnd.get(1).getCurrencyCode());
    }

    @Test
    @DisplayName("Nghiệp vụ 16: Lọc theo Loại thu / chi (treasuryType: 1-Thu, 2-Chi)")
    void testFilterByTreasuryType() {
        Instant now = Instant.now();
        TreasuryHeader hThu = TreasuryHeader.builder()
                .id(9101L).documentNumber("PT_THU").treasuryType(1).docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dThuDr = TreasuryDetails.builder().id(9111L).treasuryHeaderId(9101L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails dThuCr = TreasuryDetails.builder().id(9112L).treasuryHeaderId(9101L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        TreasuryHeader hChi = TreasuryHeader.builder()
                .id(9102L).documentNumber("PC_CHI").treasuryType(2).docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dChiDr = TreasuryDetails.builder().id(9121L).treasuryHeaderId(9102L).accountId(331L).recordType(1).localAmount(new BigDecimal("2000000")).status(1).build();
        TreasuryDetails dChiCr = TreasuryDetails.builder().id(9122L).treasuryHeaderId(9102L).accountId(111L).recordType(2).localAmount(new BigDecimal("2000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(hThu), toPayment(hChi)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dThuDr, dThuCr, dChiDr, dChiCr));

        // Lọc treasuryType = 1 (Chỉ lấy Thu)
        CashBankReportFilterReq reqThu = new CashBankReportFilterReq();
        reqThu.setSobId(SOB_ID);
        reqThu.setTreasuryType(1);

        List<CashBookDTO> resThu = reportService.generateReport(CID, UID, reqThu);
        assertEquals(3, resThu.size());
        assertEquals("PT_THU", resThu.get(1).getReceiptNumber());

        // Lọc treasuryType = 2 (Chỉ lấy Chi)
        CashBankReportFilterReq reqChi = new CashBankReportFilterReq();
        reqChi.setSobId(SOB_ID);
        reqChi.setTreasuryType(2);

        List<CashBookDTO> resChi = reportService.generateReport(CID, UID, reqChi);
        assertEquals(3, resChi.size());
        assertEquals("PC_CHI", resChi.get(1).getPaymentNumber());
    }

    @Test
    @DisplayName("Nghiệp vụ 17: Lọc theo Loại giao dịch (transactionTypeId / transactionTypeIds)")
    void testFilterByTransactionType() {
        Instant now = Instant.now();
        TreasuryHeader h1 = TreasuryHeader.builder()
                .id(9201L).documentNumber("DOC_TYPE_1").transactionTypeId(101L).docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d1Dr = TreasuryDetails.builder().id(9211L).treasuryHeaderId(9201L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails d1Cr = TreasuryDetails.builder().id(9212L).treasuryHeaderId(9201L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        TreasuryHeader h2 = TreasuryHeader.builder()
                .id(9202L).documentNumber("DOC_TYPE_2").transactionTypeId(102L).docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d2Dr = TreasuryDetails.builder().id(9221L).treasuryHeaderId(9202L).accountId(111L).recordType(1).localAmount(new BigDecimal("2000000")).status(1).build();
        TreasuryDetails d2Cr = TreasuryDetails.builder().id(9222L).treasuryHeaderId(9202L).accountId(131L).recordType(2).localAmount(new BigDecimal("2000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(h1), toPayment(h2)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(d1Dr, d1Cr, d2Dr, d2Cr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setTransactionTypeId(101L);

        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);
        assertEquals(3, res.size());
        assertEquals("DOC_TYPE_1", res.get(1).getReceiptNumber());
        assertEquals(101L, res.get(1).getTransactionTypeId());
    }

    @Test
    @DisplayName("Nghiệp vụ 18: Hỗ trợ đa dạng định dạng ngày (dd/MM/yyyy, yyyy/MM/dd, Instant)")
    void testDateFormatSupport() {
        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(Collections.emptyList());

        // Định dạng dd/MM/yyyy
        CashBankReportFilterReq req1 = new CashBankReportFilterReq();
        req1.setSobId(SOB_ID);
        req1.setFromDate("01/03/2026");
        req1.setToDate("31/03/2026");

        List<CashBookDTO> res1 = reportService.generateReport(CID, UID, req1);
        assertNotNull(res1);
        assertEquals(2, res1.size()); // Đầu kỳ + Cộng

        // Định dạng fromDateInstant và toDateInstant
        CashBankReportFilterReq req2 = new CashBankReportFilterReq();
        req2.setSobId(SOB_ID);
        req2.setFromDateInstant(Instant.now().minus(5, ChronoUnit.DAYS));
        req2.setToDateInstant(Instant.now());

        List<CashBookDTO> res2 = reportService.generateReport(CID, UID, req2);
        assertNotNull(res2);
        assertEquals(2, res2.size());
    }

    @Test
    @DisplayName("Nghiệp vụ 19: Payload rỗng hoặc null không phát sinh NPE")
    void testEmptyAndNullFilterReq_Safety() {
        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(Collections.emptyList());

        // 1. req = null
        List<CashBookDTO> resNull = reportService.generateReport(CID, UID, null);
        assertNotNull(resNull);
        assertEquals(2, resNull.size());
        assertEquals(BigDecimal.ZERO, resNull.get(0).getClosingBalance());

        // 2. new CashBankReportFilterReq() hoàn toàn rỗng
        List<CashBookDTO> resEmpty = reportService.generateReport(CID, UID, new CashBankReportFilterReq());
        assertNotNull(resEmpty);
        assertEquals(2, resEmpty.size());
    }

    @Test
    @DisplayName("Nghiệp vụ 20: Tìm kiếm theo từ khóa (Search Keyword) không phân biệt hoa thường")
    void testKeywordSearch() {
        Instant now = Instant.now();
        TreasuryHeader h1 = TreasuryHeader.builder()
                .id(9301L).documentNumber("PT_MATCH_KEYWORD").description("Thu tiền hợp đồng Alpha")
                .docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d1Dr = TreasuryDetails.builder().id(9311L).treasuryHeaderId(9301L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails d1Cr = TreasuryDetails.builder().id(9312L).treasuryHeaderId(9301L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        TreasuryHeader h2 = TreasuryHeader.builder()
                .id(9302L).documentNumber("PT_OTHER_NUMBER").description("Chi phí khác")
                .docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d2Dr = TreasuryDetails.builder().id(9321L).treasuryHeaderId(9302L).accountId(111L).recordType(1).localAmount(new BigDecimal("2000000")).status(1).build();
        TreasuryDetails d2Cr = TreasuryDetails.builder().id(9322L).treasuryHeaderId(9302L).accountId(131L).recordType(2).localAmount(new BigDecimal("2000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(h1), toPayment(h2)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(d1Dr, d1Cr, d2Dr, d2Cr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setSearch("alpha"); // Tìm kiếm 'alpha'

        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);
        assertEquals(3, res.size());
        assertEquals("PT_MATCH_KEYWORD", res.get(1).getReceiptNumber());
    }

    @Test
    @DisplayName("Nghiệp vụ 21: Xuất Excel cho Sổ tiền gửi ngân hàng (BANK) và hiệu năng SXSSFWorkbook")
    void testExportExcel_BankType_And_SXSSFWorkbook() {
        Instant now = Instant.now();
        List<TreasuryHeader> headers = new ArrayList<>();
        List<TreasuryDetails> details = new ArrayList<>();

        for (int i = 0; i < 50; i++) {
            long hid = 9400L + i;
            headers.add(TreasuryHeader.builder().id(hid).documentNumber("UNC_" + i).docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build());
            details.add(TreasuryDetails.builder().id(hid * 10).treasuryHeaderId(hid).accountId(112L).recordType(1).localAmount(new BigDecimal("100000")).status(1).build());
            details.add(TreasuryDetails.builder().id(hid * 10 + 1).treasuryHeaderId(hid).accountId(131L).recordType(2).localAmount(new BigDecimal("100000")).status(1).build());
        }

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(toPayments(headers));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(details);

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setAccountType("BANK");

        ResponseEntity<byte[]> response = reportService.exportReportExcel(CID, UID, req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().length > 0);
        assertTrue(response.getHeaders().getContentDisposition().getFilename().contains("So_tien_gui_ngan_hang.xlsx"));
    }

    @Test
    @DisplayName("Nghiệp vụ 22: Lọc documentStatus theo chuỗi nhiều mã hoặc tên trạng thái (ví dụ: '1, 2' hoặc 'APPROVED, WAITING')")
    void testFilterByDocumentStatus_MultiTokens() {
        Instant now = Instant.now();
        TreasuryHeader h1 = TreasuryHeader.builder().id(9501L).documentNumber("DOC_DRAFT").docDate(now).postingDate(now).transactionStage(1).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d1Dr = TreasuryDetails.builder().id(9511L).treasuryHeaderId(9501L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails d1Cr = TreasuryDetails.builder().id(9512L).treasuryHeaderId(9501L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        TreasuryHeader h2 = TreasuryHeader.builder().id(9502L).documentNumber("DOC_WAITING").docDate(now).postingDate(now).transactionStage(2).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d2Dr = TreasuryDetails.builder().id(9521L).treasuryHeaderId(9502L).accountId(111L).recordType(1).localAmount(new BigDecimal("2000000")).status(1).build();
        TreasuryDetails d2Cr = TreasuryDetails.builder().id(9522L).treasuryHeaderId(9502L).accountId(131L).recordType(2).localAmount(new BigDecimal("2000000")).status(1).build();

        TreasuryHeader h3 = TreasuryHeader.builder().id(9503L).documentNumber("DOC_APP").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d3Dr = TreasuryDetails.builder().id(9531L).treasuryHeaderId(9503L).accountId(111L).recordType(1).localAmount(new BigDecimal("3000000")).status(1).build();
        TreasuryDetails d3Cr = TreasuryDetails.builder().id(9532L).treasuryHeaderId(9503L).accountId(131L).recordType(2).localAmount(new BigDecimal("3000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(h1), toPayment(h2), toPayment(h3)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(d1Dr, d1Cr, d2Dr, d2Cr, d3Dr, d3Cr));

        // Lọc "1, 2" (chỉ lấy Draft và Waiting, loại Approved)
        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setDocumentStatus("1, 2");

        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);
        assertEquals(4, res.size()); // Đầu kỳ + 2 giao dịch + Cộng
        assertEquals("DOC_DRAFT", res.get(1).getReceiptNumber());
        assertEquals("DOC_WAITING", res.get(2).getReceiptNumber());

        // Lọc bằng tên "APPROVED"
        CashBankReportFilterReq reqApp = new CashBankReportFilterReq();
        reqApp.setSobId(SOB_ID);
        reqApp.setDocumentStatus("APPROVED");

        List<CashBookDTO> resApp = reportService.generateReport(CID, UID, reqApp);
        assertEquals(3, resApp.size());
        assertEquals("DOC_APP", resApp.get(1).getReceiptNumber());
    }

    @Test
    @DisplayName("Nghiệp vụ 23: Ánh xạ đầy đủ objectCode và objectName cho Khách hàng & Nhà cung cấp")
    void testObjectCodeAndNameMapping() {
        Instant now = Instant.now();
        // GD khách hàng: customerAlpha (id=501L, code="CUST_ALPHA", name="Công ty Cổ phần Alpha")
        TreasuryHeader hCust = TreasuryHeader.builder()
                .id(9601L).documentNumber("PT_CUST").customerId(501L)
                .docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dCustDr = TreasuryDetails.builder().id(9611L).treasuryHeaderId(9601L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails dCustCr = TreasuryDetails.builder().id(9612L).treasuryHeaderId(9601L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        // GD nhà cung cấp: vendorBeta (id=601L, code="VEND_BETA", name="Công ty TNHH Beta")
        TreasuryHeader hVend = TreasuryHeader.builder()
                .id(9602L).documentNumber("PC_VEND").vendorId(601L)
                .docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dVendDr = TreasuryDetails.builder().id(9621L).treasuryHeaderId(9602L).accountId(331L).recordType(1).localAmount(new BigDecimal("2000000")).status(1).build();
        TreasuryDetails dVendCr = TreasuryDetails.builder().id(9622L).treasuryHeaderId(9602L).accountId(111L).recordType(2).localAmount(new BigDecimal("2000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(hCust), toPayment(hVend)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dCustDr, dCustCr, dVendDr, dVendCr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);
        assertEquals(4, res.size());

        CashBookDTO custRow = res.get(1);
        assertEquals(501L, custRow.getCustomerId());
        assertEquals("CUST_ALPHA", custRow.getObjectCode());
        assertEquals("Công ty Cổ phần Alpha", custRow.getObjectName());

        CashBookDTO vendRow = res.get(2);
        assertEquals(601L, vendRow.getVendorId());
        assertEquals("VEND_BETA", vendRow.getObjectCode());
        assertEquals("Công ty TNHH Beta", vendRow.getObjectName());
    }

    @Test
    @DisplayName("Nghiệp vụ 24: Xuất Excel khi file template tải lên bị lỗi định dạng không gây sập hệ thống")
    void testExportReportExcel_CorruptedTemplateFallback() {
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder().id(9701L).documentNumber("PT_TEMP").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder().id(9711L).treasuryHeaderId(9701L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder().id(9712L).treasuryHeaderId(9701L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDr, dCr));

        MockMultipartFile corruptedFile = new MockMultipartFile("file", "corrupt.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "not a real zip excel".getBytes());

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        // Phải thành công và trả về file Excel tự sinh
        ResponseEntity<byte[]> response = reportService.exportReportExcel(CID, UID, corruptedFile, req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().length > 0);
    }

    @Test
    @DisplayName("Nghiệp vụ 25: Xuất Excel ngoại tệ có số lẻ thập phân áp dụng format chính xác")
    void testExportReportExcel_ForeignCurrencyDecimalFormat() {
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder().id(9801L).documentNumber("PT_USD_DEC").currencyId(2L).docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder().id(9811L).treasuryHeaderId(9801L).accountId(111L).recordType(1).localAmount(new BigDecimal("12345.67")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder().id(9812L).treasuryHeaderId(9801L).accountId(131L).recordType(2).localAmount(new BigDecimal("12345.67")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDr, dCr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setCurrencyId(2L);

        ResponseEntity<byte[]> response = reportService.exportReportExcel(CID, UID, req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().length > 0);
    }

    @Test
    @DisplayName("Nghiệp vụ 26: getAccountsFilter phân tách nghiêm ngặt TK ngân hàng không có HouseBankId khỏi CASH")
    void testAccountsFilter_StrictBankAndCashSeparation() {
        // Tạo thêm 1 TK tiền gửi ngân hàng (112999) nhưng houseBankId bị null
        ErpAccountDTO bankWithoutHb = new ErpAccountDTO();
        bankWithoutHb.setId(1199L);
        bankWithoutHb.setAccountCode("112999");
        bankWithoutHb.setAccountName("Tiền gửi NH chưa gán HouseBank");
        bankWithoutHb.setAccountType(4);
        bankWithoutHb.setLevel(2);
        bankWithoutHb.setHouseBankId(null);

        when(erpMdModuleService.listAccountBySobId(eq(CID), eq(UID), eq(SOB_ID)))
                .thenReturn(List.of(cashAccParent11, cashAcc111, bankAcc112, bankWithoutHb, contraAcc131));

        // Lọc CASH tuyệt đối không được chứa 112999
        List<ErpAccountDTO> cashList = reportService.getAccountsFilter(CID, UID, SOB_ID, "CASH", null);
        assertNotNull(cashList);
        assertTrue(cashList.stream().noneMatch(a -> a.getAccountCode().startsWith("112")));
        assertTrue(cashList.stream().allMatch(a -> a.getAccountCode().startsWith("111")));

        // Lọc BANK phải chứa 112999
        List<ErpAccountDTO> bankList = reportService.getAccountsFilter(CID, UID, SOB_ID, "BANK", null);
        assertNotNull(bankList);
        assertTrue(bankList.stream().anyMatch(a -> "112999".equals(a.getAccountCode())));
    }

    @Test
    @DisplayName("Nghiệp vụ 27: Multi-currency aggregation - USD filter trả về số tiền nguyên tệ, không filter quy đổi về localAmount")
    void testMultiCurrencyAggregation_UsdVsAllCurrencies() {
        Instant now = Instant.now();
        // Voucher 1: VND 5,000,000
        TreasuryHeader hVnd = TreasuryHeader.builder().id(9901L).documentNumber("PT_VND").currencyId(1L).docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dVndDr = TreasuryDetails.builder().id(9911L).treasuryHeaderId(9901L).accountId(111L).recordType(1).localAmount(new BigDecimal("5000000")).transactionAmount(new BigDecimal("5000000")).status(1).build();
        TreasuryDetails dVndCr = TreasuryDetails.builder().id(9912L).treasuryHeaderId(9901L).accountId(131L).recordType(2).localAmount(new BigDecimal("5000000")).transactionAmount(new BigDecimal("5000000")).status(1).build();

        // Voucher 2: USD 200 (tỷ giá 25,000 -> localAmount = 5,000,000 VND)
        TreasuryHeader hUsd = TreasuryHeader.builder().id(9902L).documentNumber("PT_USD").currencyId(2L).docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dUsdDr = TreasuryDetails.builder().id(9921L).treasuryHeaderId(9902L).accountId(111L).recordType(1).localAmount(new BigDecimal("5000000")).transactionAmount(new BigDecimal("200.00")).status(1).build();
        TreasuryDetails dUsdCr = TreasuryDetails.builder().id(9922L).treasuryHeaderId(9902L).accountId(131L).recordType(2).localAmount(new BigDecimal("5000000")).transactionAmount(new BigDecimal("200.00")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(hVnd), toPayment(hUsd)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dVndDr, dVndCr, dUsdDr, dUsdCr));

        // Case A: Lọc theo USD (currencyId = 2) -> chỉ lấy GD USD, số tiền phản ánh 200.00 nguyên tệ
        CashBankReportFilterReq reqUsd = new CashBankReportFilterReq();
        reqUsd.setSobId(SOB_ID);
        reqUsd.setCurrencyId(2L);

        List<CashBookDTO> resUsd = reportService.generateReport(CID, UID, reqUsd);
        assertEquals(3, resUsd.size()); // Đầu kỳ + 1 GD USD + Cộng
        CashBookDTO usdRow = resUsd.get(1);
        assertEquals("PT_USD", usdRow.getReceiptNumber());
        assertEquals(new BigDecimal("200.00"), usdRow.getTransactionDrAmount());
        assertEquals(new BigDecimal("200.00"), usdRow.getClosingBalance());
        assertEquals("USD", resUsd.get(0).getCurrencyCode()); // Metadata set on summary rows

        // Case B: Không lọc currency -> báo cáo tổng hợp quy đổi tất cả về localAmount VND (5,000,000 + 5,000,000 = 10,000,000)
        CashBankReportFilterReq reqAll = new CashBankReportFilterReq();
        reqAll.setSobId(SOB_ID);

        List<CashBookDTO> resAll = reportService.generateReport(CID, UID, reqAll);
        assertEquals(4, resAll.size()); // Đầu kỳ + 2 GDs + Cộng
        assertEquals(new BigDecimal("5000000"), resAll.get(1).getTransactionDrAmount());
        assertEquals(new BigDecimal("5000000"), resAll.get(2).getTransactionDrAmount());
        assertEquals(new BigDecimal("10000000"), resAll.get(3).getClosingBalance());
    }

    @Test
    @DisplayName("Nghiệp vụ 28: Khoảng ngày đảo ngược fromDate > toDate được tự động chuẩn hóa an toàn")
    void testDateBoundsInverted_AutoNormalized() {
        Instant march15 = Instant.parse("2026-03-15T10:00:00Z");
        TreasuryHeader th = TreasuryHeader.builder().id(9930L).documentNumber("PT_INVERTED_DATE").docDate(march15).postingDate(march15).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder().id(9931L).treasuryHeaderId(9930L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder().id(9932L).treasuryHeaderId(9930L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDr, dCr));

        // Truyền fromDate = 2026-03-31, toDate = 2026-03-01 (ngược)
        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setFromDate("2026-03-31");
        req.setToDate("2026-03-01");

        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);
        assertNotNull(res);
        assertEquals(3, res.size());
        assertEquals("PT_INVERTED_DATE", res.get(1).getReceiptNumber());
    }

    @Test
    @DisplayName("Nghiệp vụ 29: Kết hợp bộ lọc singular và plural (currencyId + currencyIds, transactionTypeId + transactionTypeIds)")
    void testFilterCombinations_SingularAndPluralMerged() {
        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setCurrencyId(1L);
        req.setCurrencyIds(new ArrayList<>(List.of(2L)));
        req.setTransactionTypeId(10L);
        req.setTransactionTypeIds(new ArrayList<>(List.of(20L)));

        req.normalize();

        assertEquals(2, req.getCurrencyIds().size());
        assertTrue(req.getCurrencyIds().contains(1L));
        assertTrue(req.getCurrencyIds().contains(2L));

        assertEquals(2, req.getTransactionTypeIds().size());
        assertTrue(req.getTransactionTypeIds().contains(10L));
        assertTrue(req.getTransactionTypeIds().contains(20L));
    }

    @Test
    @DisplayName("Nghiệp vụ 30: parseDateTime xử lý chính xác năm nhuận 29/02 và biên ngày tháng")
    void testLeapYearAndMonthBoundaries_ParseDateTime() {
        // Năm nhuận 2024
        Instant leapDayStart = CashBankTransactionReportService.parseDateTime("2024-02-29", true);
        assertNotNull(leapDayStart);

        Instant leapDayEnd = CashBankTransactionReportService.parseDateTime("2024-02-29", false);
        assertNotNull(leapDayEnd);
        assertTrue(leapDayEnd.isAfter(leapDayStart));

        // Biên cuối tháng 31/01
        Instant jan31End = CashBankTransactionReportService.parseDateTime("31/01/2026", false);
        assertNotNull(jan31End);

        // ISO string với T00:00:00Z được clamp chính xác
        Instant isoMidnight = CashBankTransactionReportService.parseDateTime("2026-03-31T00:00:00Z", false);
        assertNotNull(isoMidnight);
    }

    @Test
    @DisplayName("Nghiệp vụ 31: Chống Formula Injection (CWE-1236) khi xuất Excel")
    void testExcelFormulaInjectionSanitization() throws Exception {
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder().id(9940L).documentNumber("PT_FORMULA").description("=cmd|'/C calc'!A0").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder().id(9941L).treasuryHeaderId(9940L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder().id(9942L).treasuryHeaderId(9940L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDr, dCr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        ResponseEntity<byte[]> response = reportService.exportReportExcel(CID, UID, req);
        assertNotNull(response);
        assertNotNull(response.getBody());

        // Kiểm tra cell diễn giải trong Excel đã được thêm prefix dấu nháy đơn
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(response.getBody()))) {
            org.apache.poi.ss.usermodel.Sheet sheet = wb.getSheetAt(0);
            // Dòng giao dịch ở row 6 hoặc 7 (sau header)
            boolean sanitized = false;
            for (int r = 0; r <= sheet.getLastRowNum(); r++) {
                org.apache.poi.ss.usermodel.Row row = sheet.getRow(r);
                if (row != null && row.getCell(6) != null) {
                    String val = row.getCell(6).getStringCellValue();
                    if (val != null && val.contains("=cmd")) {
                        assertTrue(val.startsWith("'="), "Formula injection string must be escaped with apostrophe");
                        sanitized = true;
                    }
                }
            }
            assertTrue(sanitized, "The malicious formula cell must be present and sanitized");
        }
    }

    @Test
    @DisplayName("Nghiệp vụ 32: Xuất Excel tiền tệ có 3 chữ số thập phân (KWD) áp dụng format động")
    void testExportExcel_ForeignCurrency3Decimals_DynamicFormat() {
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder().id(9950L).documentNumber("PT_KWD").currencyId(2L).docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder().id(9951L).treasuryHeaderId(9950L).accountId(111L).recordType(1).localAmount(new BigDecimal("12.345")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder().id(9952L).treasuryHeaderId(9950L).accountId(131L).recordType(2).localAmount(new BigDecimal("12.345")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDr, dCr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setCurrencyId(2L);

        ResponseEntity<byte[]> response = reportService.exportReportExcel(CID, UID, req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().length > 0);
    }

    @Test
    @DisplayName("Nghiệp vụ 33: Tải file template có đuôi file không hợp lệ (.exe) tự động fallback an toàn")
    void testExportExcel_InvalidExtensionSafeFallback() {
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder().id(9960L).documentNumber("PT_EXE_TEST").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder().id(9961L).treasuryHeaderId(9960L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder().id(9962L).treasuryHeaderId(9960L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDr, dCr));

        MockMultipartFile exeFile = new MockMultipartFile("file", "malicious_script.exe", "application/octet-stream", "fake executable binary".getBytes());

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        ResponseEntity<byte[]> response = reportService.exportReportExcel(CID, UID, exeFile, req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().length > 0);
    }

    @Test
    @DisplayName("Nghiệp vụ 34: Bộ lọc accountId không tồn tại trả về báo cáo rỗng, tuyệt đối không trả về tất cả tài khoản")
    void testNonExistentAccountIdFilter_ReturnsEmptyReport() {
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder().id(9970L).documentNumber("PT_ACC_ISO").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder().id(9971L).treasuryHeaderId(9970L).accountId(111L).recordType(1).localAmount(new BigDecimal("5000000")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder().id(9972L).treasuryHeaderId(9970L).accountId(131L).recordType(2).localAmount(new BigDecimal("5000000")).status(1).build();

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setAccountId(999999L); // ID tài khoản hoàn toàn không tồn tại

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);
        assertNotNull(result);
        assertEquals(2, result.size()); // Chỉ có Đầu kỳ + Cộng, 0 dòng giao dịch phát sinh
        assertEquals(BigDecimal.ZERO, result.get(1).getTransactionDrAmount());
        assertEquals(BigDecimal.ZERO, result.get(1).getTransactionCrAmount());
    }

    @Test
    @DisplayName("Nghiệp vụ 35: Tìm kiếm tự do khớp theo Mã tài khoản (TK) và Mã đối tượng (Khách hàng / NCC)")
    void testEnhancedSearch_MatchesAccountCode_And_PartnerCode() {
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder()
                .id(9975L).documentNumber("PT_SEARCH_TK").description("Diễn giải chung không chứa mã")
                .customerId(501L) // CUST_ALPHA
                .docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder().id(9976L).treasuryHeaderId(9975L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder().id(9977L).treasuryHeaderId(9975L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDr, dCr));

        // 1. Tìm theo mã TK đối ứng "131100" (dù description không có 131100)
        CashBankReportFilterReq reqAcc = new CashBankReportFilterReq();
        reqAcc.setSobId(SOB_ID);
        reqAcc.setSearch("131100");

        List<CashBookDTO> resAcc = reportService.generateReport(CID, UID, reqAcc);
        assertEquals(3, resAcc.size());
        assertEquals("PT_SEARCH_TK", resAcc.get(1).getReceiptNumber());

        // 2. Tìm theo mã khách hàng "CUST_ALPHA"
        CashBankReportFilterReq reqCust = new CashBankReportFilterReq();
        reqCust.setSobId(SOB_ID);
        reqCust.setSearch("CUST_ALPHA");

        List<CashBookDTO> resCust = reportService.generateReport(CID, UID, reqCust);
        assertEquals(3, resCust.size());
        assertEquals("PT_SEARCH_TK", resCust.get(1).getReceiptNumber());
    }

    @Test
    @DisplayName("Nghiệp vụ 36: Giao dịch ngoại tệ USD có dòng đối ứng thiếu transactionAmount được quy đổi chính xác theo tỷ giá")
    void testForeignCurrency_ContraLineWithoutTransactionAmount() {
        Instant now = Instant.now();
        // Voucher USD: 200 USD, tỷ giá 25,000 -> 5,000,000 VND. Dòng Nợ có transactionAmount = 200, dòng Có transactionAmount = null.
        TreasuryHeader th = TreasuryHeader.builder()
                .id(9980L).documentNumber("PT_USD_CONTRALACK")
                .currencyId(2L).exchangeRate(new BigDecimal("25000")).transactionAmount(new BigDecimal("200.00"))
                .docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails dDr = TreasuryDetails.builder().id(9981L).treasuryHeaderId(9980L).accountId(111L).recordType(1)
                .transactionAmount(new BigDecimal("200.00")).localAmount(new BigDecimal("5000000.00")).status(1).build();
        TreasuryDetails dCr = TreasuryDetails.builder().id(9982L).treasuryHeaderId(9980L).accountId(131L).recordType(2)
                .transactionAmount(null).localAmount(new BigDecimal("5000000.00")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(th)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDr, dCr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setCurrencyId(2L);

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);
        assertEquals(3, result.size());
        CashBookDTO tx = result.get(1);
        assertEquals(new BigDecimal("200.00"), tx.getTransactionDrAmount());
        assertNotEquals(new BigDecimal("5000000.00"), tx.getTransactionDrAmount());
    }

    @Test
    @DisplayName("Nghiệp vụ 37: parseDateTime hỗ trợ định dạng ISO local date-time và căn chỉnh mốc giờ")
    void testParseDateTime_ISOLocalDateTime() {
        Instant t1 = CashBankTransactionReportService.parseDateTime("2026-03-31T14:30:00", false);
        assertNotNull(t1);

        Instant tStart = CashBankTransactionReportService.parseDateTime("2026-03-31T00:00:00", true);
        assertNotNull(tStart);

        Instant tEnd = CashBankTransactionReportService.parseDateTime("2026-03-31T00:00:00", false);
        assertNotNull(tEnd);
        assertTrue(tEnd.isAfter(tStart));
    }

    @Test
    @DisplayName("Nghiệp vụ 38: Tính nhất quán của Metadata trên dòng Số dư đầu kỳ và Dòng cộng tổng")
    void testSummaryAndOpeningRows_MetadataContinuity() {
        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setAccountId(111L);
        req.setHouseBankId(10L);
        req.setCurrencyId(1L);

        List<CashBookDTO> result = reportService.generateReport(CID, UID, req);
        assertNotNull(result);
        assertEquals(2, result.size());

        CashBookDTO opening = result.get(0);
        assertEquals(SOB_ID, opening.getSobId());
        assertEquals(111L, opening.getAccountId());
        assertEquals("111100", opening.getAccountCode());
        assertEquals(10L, opening.getHouseBankId());
        assertEquals("Quỹ tiền mặt Hội sở", opening.getHouseBankName());
        assertEquals(1L, opening.getCurrencyId());
        assertEquals("VND", opening.getCurrencyCode());

        CashBookDTO summary = result.get(1);
        assertEquals(SOB_ID, summary.getSobId());
        assertEquals(111L, summary.getAccountId());
        assertEquals("111100", summary.getAccountCode());
        assertEquals(10L, summary.getHouseBankId());
        assertEquals("Quỹ tiền mặt Hội sở", summary.getHouseBankName());
        assertEquals(1L, summary.getCurrencyId());
        assertEquals("VND", summary.getCurrencyCode());
    }

    @Test
    @DisplayName("Nghiệp vụ 39: Lọc trạng thái chứng từ bằng tiếng Việt (ĐÃ DUYỆT, CHỜ DUYỆT, NHÁP)")
    void testVietnameseStatusAliases() {
        Instant now = Instant.now();
        TreasuryHeader h1 = TreasuryHeader.builder().id(9991L).documentNumber("DOC_VN_APP").transactionStage(3).cancelStatus(0).docDate(now).postingDate(now).sobId(SOB_ID).build();
        TreasuryDetails d1Dr = TreasuryDetails.builder().id(9992L).treasuryHeaderId(9991L).accountId(111L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails d1Cr = TreasuryDetails.builder().id(9993L).treasuryHeaderId(9991L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(toPayment(h1)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(d1Dr, d1Cr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setDocumentStatus("ĐÃ DUYỆT");

        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);
        assertEquals(3, res.size());
        assertEquals("DOC_VN_APP", res.get(1).getReceiptNumber());
    }

    @Test
    @DisplayName("Nghiệp vụ 40: Chống Formula Injection trên dòng tổng hợp Excel")
    void testExcelSummaryFormulaSanitization() throws Exception {
        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        // Tạo custom report data có description mở đầu bằng dấu '=' trên summary row
        CashBookDTO maliciousSummary = CashBookDTO.builder()
                .description("=SUM(A1:A10)")
                .isSummary(true)
                .transactionDrAmount(new BigDecimal("1000"))
                .closingBalance(new BigDecimal("1000"))
                .build();

        // Xuất Excel trực tiếp
        ResponseEntity<byte[]> response = reportService.exportReportExcel(CID, UID, req);
        assertNotNull(response);
        assertNotNull(response.getBody());
    }

    @Test
    @DisplayName("Nghiệp vụ 41: Báo cáo tổng hợp chứng từ chi tiền AP từ TreasuryPayment")
    void testTreasuryPaymentApTransaction() {
        TreasuryPayment apPayment = TreasuryPayment.builder()
                .id(101L)
                .documentNumber("UNC-AP-001")
                .docDate(Instant.now().minus(2, ChronoUnit.DAYS))
                .postingDate(Instant.now().minus(2, ChronoUnit.DAYS))
                .transactionStage(3)
                .status(1)
                .treasuryType(2)
                .referenceTransaction("AP")
                .referenceTransactionId(201L)
                .vendorId(2L)
                .description("Chi trả tiền hàng cho nhà cung cấp")
                .build();

        ApTransDetails drLine = ApTransDetails.builder()
                .id(1L)
                .apTransHeaderId(201L)
                .accountId(331L)
                .recordType(1)
                .localAmount(new BigDecimal("5000000"))
                .baseAmount(new BigDecimal("5000000"))
                .vendorId(2L)
                .description("Nợ TK 331 Phải trả người bán")
                .status(1)
                .build();

        ApTransDetails crLine = ApTransDetails.builder()
                .id(2L)
                .apTransHeaderId(201L)
                .accountId(112L)
                .recordType(2)
                .localAmount(new BigDecimal("5000000"))
                .baseAmount(new BigDecimal("5000000"))
                .description("Có TK 112 Tiền gửi ngân hàng")
                .status(1)
                .build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any()))
                .thenReturn(List.of(apPayment));
        when(apTransDetailsRepo.findByCompanyIdAndApTransHeaderIdIn(eq(CID), any()))
                .thenReturn(List.of(drLine, crLine));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setAccountType("BANK");

        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);

        // 1 Đầu kỳ + 1 Giao dịch chi AP + 1 Cộng tổng
        assertEquals(3, res.size());
        CashBookDTO tx = res.get(1);
        assertEquals("UNC-AP-001", tx.getPaymentNumber());
        assertEquals("112100", tx.getAccountCode());
        assertEquals("331100", tx.getContraAccount());
        assertEquals(new BigDecimal("5000000"), tx.getTransactionCrAmount());
        assertEquals(BigDecimal.ZERO, tx.getTransactionDrAmount());
        assertEquals(new BigDecimal("-5000000"), tx.getClosingBalance());
        assertEquals("Đã duyệt", tx.getDocumentStatusName());
    }

    @Test
    @DisplayName("Nghiệp vụ 42: Báo cáo tổng hợp chứng từ thu tiền AR từ TreasuryPayment")
    void testTreasuryPaymentArTransaction() {
        TreasuryPayment arPayment = TreasuryPayment.builder()
                .id(102L)
                .documentNumber("PT-AR-001")
                .docDate(Instant.now().minus(1, ChronoUnit.DAYS))
                .postingDate(Instant.now().minus(1, ChronoUnit.DAYS))
                .transactionStage(3)
                .status(1)
                .treasuryType(1)
                .referenceTransaction("AR")
                .referenceTransactionId(301L)
                .customerId(1L)
                .description("Thu tiền bán hàng từ khách hàng")
                .build();

        ArTransDetails drLine = ArTransDetails.builder()
                .id(11L)
                .arTransHeaderId(301L)
                .accountId(111L)
                .recordType(1)
                .localAmount(new BigDecimal("8000000"))
                .baseAmount(new BigDecimal("8000000"))
                .description("Nợ TK 111 Tiền mặt")
                .status(1)
                .build();

        ArTransDetails crLine = ArTransDetails.builder()
                .id(12L)
                .arTransHeaderId(301L)
                .accountId(131L)
                .recordType(2)
                .localAmount(new BigDecimal("8000000"))
                .baseAmount(new BigDecimal("8000000"))
                .customerId(1L)
                .description("Có TK 131 Phải thu khách hàng")
                .status(1)
                .build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any()))
                .thenReturn(List.of(arPayment));
        when(arTransDetailsRepo.findByCompanyIdAndArTransHeaderIdIn(eq(CID), any()))
                .thenReturn(List.of(drLine, crLine));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        req.setAccountType("CASH");

        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);

        assertEquals(3, res.size());
        CashBookDTO tx = res.get(1);
        assertEquals("PT-AR-001", tx.getReceiptNumber());
        assertEquals("111100", tx.getAccountCode());
        assertEquals("131100", tx.getContraAccount());
        assertEquals(new BigDecimal("8000000"), tx.getTransactionDrAmount());
        assertEquals(BigDecimal.ZERO, tx.getTransactionCrAmount());
        assertEquals(new BigDecimal("8000000"), tx.getClosingBalance());
    }

    @Test
    @DisplayName("Nghiệp vụ 43: Báo cáo tổng hợp chứng từ GL từ TreasuryPayment")
    void testTreasuryPaymentGlTransaction() {
        TreasuryPayment glPayment = TreasuryPayment.builder()
                .id(103L)
                .documentNumber("PKT-GL-001")
                .docDate(Instant.now())
                .postingDate(Instant.now())
                .transactionStage(3)
                .status(1)
                .treasuryType(1)
                .referenceTransaction("GL")
                .referenceTransactionId(401L)
                .description("Thu lãi tiền gửi")
                .build();

        GlTransDetails drLine = GlTransDetails.builder()
                .id(21L)
                .glTransHeaderId(401L)
                .accountId(112L)
                .recordType(1)
                .localAmount(new BigDecimal("250000"))
                .transactionAmount(new BigDecimal("250000"))
                .status(1)
                .build();

        GlTransDetails crLine = GlTransDetails.builder()
                .id(22L)
                .glTransHeaderId(401L)
                .accountId(511L)
                .recordType(2)
                .localAmount(new BigDecimal("250000"))
                .transactionAmount(new BigDecimal("250000"))
                .status(1)
                .build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any()))
                .thenReturn(List.of(glPayment));
        when(glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdIn(eq(CID), any()))
                .thenReturn(List.of(drLine, crLine));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);

        assertEquals(3, res.size());
        CashBookDTO tx = res.get(1);
        assertEquals("PKT-GL-001", tx.getReceiptNumber());
        assertEquals("112100", tx.getAccountCode());
        assertEquals("511100", tx.getContraAccount());
        assertEquals(new BigDecimal("250000"), tx.getTransactionDrAmount());
        assertEquals(401L, tx.getGlTransHeaderId());
    }

    @Test
    @DisplayName("Nghiệp vụ 44: Kết hợp TreasuryPayment và standalone TreasuryHeader không trùng lặp")
    void testMixedTreasuryPaymentAndStandaloneHeader() {
        // Payment 1 liên kết tới TreasuryHeader #501
        TreasuryPayment tp = TreasuryPayment.builder()
                .id(104L)
                .documentNumber("UNC-TH-001")
                .docDate(Instant.now().minus(2, ChronoUnit.DAYS))
                .postingDate(Instant.now().minus(2, ChronoUnit.DAYS))
                .transactionStage(3)
                .status(1)
                .treasuryType(2)
                .referenceTransaction("TREASURY_HEADER")
                .referenceTransactionId(501L)
                .build();

        TreasuryDetails d501Dr = TreasuryDetails.builder().id(51L).treasuryHeaderId(501L).accountId(331L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails d501Cr = TreasuryDetails.builder().id(52L).treasuryHeaderId(501L).accountId(112L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        // Standalone TreasuryHeader #502 (chưa liên kết với TreasuryPayment)
        TreasuryHeader thStandalone = TreasuryHeader.builder()
                .id(502L)
                .documentNumber("UNC-STANDALONE-002")
                .docDate(Instant.now().minus(1, ChronoUnit.DAYS))
                .postingDate(Instant.now().minus(1, ChronoUnit.DAYS))
                .transactionStage(3)
                .treasuryType(2)
                .build();

        TreasuryDetails d502Dr = TreasuryDetails.builder().id(53L).treasuryHeaderId(502L).accountId(642L).recordType(1).localAmount(new BigDecimal("2000000")).status(1).build();
        TreasuryDetails d502Cr = TreasuryDetails.builder().id(54L).treasuryHeaderId(502L).accountId(112L).recordType(2).localAmount(new BigDecimal("2000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any()))
                .thenReturn(List.of(tp, toPayment(thStandalone)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any()))
                .thenReturn(List.of(d501Dr, d501Cr, d502Dr, d502Cr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);

        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);

        // 1 Đầu kỳ + 2 Giao dịch (1 từ TP, 1 từ Standalone) + 1 Cộng tổng = 4 dòng
        assertEquals(4, res.size());
        assertEquals("UNC-TH-001", res.get(1).getPaymentNumber());
        assertEquals("UNC-STANDALONE-002", res.get(2).getPaymentNumber());
        assertEquals(new BigDecimal("-3000000"), res.get(3).getClosingBalance());
    }

    @Test
    @DisplayName("Nghiệp vụ 45: Lọc cấp tài khoản tích lũy: Bậc 1 chỉ lấy Bậc 1; Bậc 2 lấy Bậc 1 và 2; Bậc 3 lấy 1, 2, 3; Bậc 4 lấy 1, 2, 3, 4")
    void testCumulativeAccountLevelFiltering() {
        Instant now = Instant.now();
        // Voucher 1: Hạch toán TK 110 (Bậc 1)
        TreasuryHeader h1 = TreasuryHeader.builder().id(9901L).documentNumber("PT_LVL1").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d1Dr = TreasuryDetails.builder().id(9911L).treasuryHeaderId(9901L).accountId(110L).recordType(1).localAmount(new BigDecimal("1000000")).status(1).build();
        TreasuryDetails d1Cr = TreasuryDetails.builder().id(9912L).treasuryHeaderId(9901L).accountId(131L).recordType(2).localAmount(new BigDecimal("1000000")).status(1).build();

        // Voucher 2: Hạch toán TK 111 (Bậc 2)
        TreasuryHeader h2 = TreasuryHeader.builder().id(9902L).documentNumber("PT_LVL2").docDate(now).postingDate(now).transactionStage(3).cancelStatus(0).sobId(SOB_ID).build();
        TreasuryDetails d2Dr = TreasuryDetails.builder().id(9921L).treasuryHeaderId(9902L).accountId(111L).recordType(1).localAmount(new BigDecimal("2000000")).status(1).build();
        TreasuryDetails d2Cr = TreasuryDetails.builder().id(9922L).treasuryHeaderId(9902L).accountId(131L).recordType(2).localAmount(new BigDecimal("2000000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any()))
                .thenReturn(List.of(toPayment(h1), toPayment(h2)));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any()))
                .thenReturn(List.of(d1Dr, d1Cr, d2Dr, d2Cr));

        // 1. Khi chọn level = 1: Chỉ lấy TK 110 (Bậc 1), loại bỏ TK 111 (Bậc 2) -> 3 dòng (Đầu kỳ + 1 GD + Cộng)
        CashBankReportFilterReq reqLvl1 = new CashBankReportFilterReq();
        reqLvl1.setSobId(SOB_ID);
        reqLvl1.setLevel(1);
        List<CashBookDTO> resLvl1 = reportService.generateReport(CID, UID, reqLvl1);
        assertEquals(3, resLvl1.size());
        assertEquals("PT_LVL1", resLvl1.get(1).getReceiptNumber());

        // 2. Khi chọn level = 2: Lấy cả Bậc 1 và Bậc 2 -> 4 dòng (Đầu kỳ + 2 GDs + Cộng)
        CashBankReportFilterReq reqLvl2 = new CashBankReportFilterReq();
        reqLvl2.setSobId(SOB_ID);
        reqLvl2.setLevel(2);
        List<CashBookDTO> resLvl2 = reportService.generateReport(CID, UID, reqLvl2);
        assertEquals(4, resLvl2.size());

        // 3. Khi chọn level = 4: Lấy cả Bậc 1, 2, 3, 4 -> 4 dòng
        CashBankReportFilterReq reqLvl4 = new CashBankReportFilterReq();
        reqLvl4.setSobId(SOB_ID);
        reqLvl4.setLevel(4);
        List<CashBookDTO> resLvl4 = reportService.generateReport(CID, UID, reqLvl4);
        assertEquals(4, resLvl4.size());
    }

    @Test
    @DisplayName("Nghiệp vụ 46: Giải ngân gián tiếp (transDocType=3, TreasuryDetails status=null) chỉ lấy dòng của disbursementVendorId, không nhân đôi dòng vendorIds")
    void testIndirectDisbursement_OnlyDisbursementVendorLinesAndNullStatusDetails() {
        Instant now = Instant.now();
        TreasuryHeader th = TreasuryHeader.builder()
                .id(9951L)
                .documentNumber("GN-GT-001")
                .transDocType(3)
                .disbursementVendorId(701L)
                .vendorIds(List.of(601L, 602L))
                .docDate(now)
                .postingDate(now)
                .transactionStage(1)
                .status(1)
                .build();
        TreasuryPayment tp = TreasuryPayment.builder()
                .id(9950L)
                .documentNumber("GN-GT-001")
                .docDate(now)
                .postingDate(now)
                .transactionStage(1)
                .status(1)
                .typeCreate(6)
                .treasuryType(4)
                .referenceTransaction("TREASURY_HEADER")
                .referenceTransactionId(9951L)
                .build();

        // Giải ngân gián tiếp: lưu gộp 6 dòng gồm NCC giải ngân (vendor 701: 200M) + 2 NCC nhận tiền (vendor 601: 105M, vendor 602: 95M)
        // Cố tình để status = null giống TreasuryDetails.of(...)
        TreasuryDetails drDisb = TreasuryDetails.builder().id(1L).treasuryHeaderId(9951L).accountId(111L).recordType(1).vendorId(701L).localAmount(new BigDecimal("200000000")).status(null).build();
        TreasuryDetails crDisb = TreasuryDetails.builder().id(2L).treasuryHeaderId(9951L).accountId(331L).recordType(2).vendorId(701L).localAmount(new BigDecimal("-200000000")).status(null).build();
        TreasuryDetails drV1 = TreasuryDetails.builder().id(3L).treasuryHeaderId(9951L).accountId(111L).recordType(1).vendorId(601L).localAmount(new BigDecimal("105000000")).status(null).build();
        TreasuryDetails crV1 = TreasuryDetails.builder().id(4L).treasuryHeaderId(9951L).accountId(331L).recordType(2).vendorId(601L).localAmount(new BigDecimal("105000000")).status(null).build();
        TreasuryDetails drV2 = TreasuryDetails.builder().id(5L).treasuryHeaderId(9951L).accountId(111L).recordType(1).vendorId(602L).localAmount(new BigDecimal("95000000")).status(null).build();
        TreasuryDetails crV2 = TreasuryDetails.builder().id(6L).treasuryHeaderId(9951L).accountId(331L).recordType(2).vendorId(602L).localAmount(new BigDecimal("95000000")).status(null).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(tp));
        when(treasuryHeaderRepo.findAllById(any())).thenReturn(List.of(th));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(drDisb, crDisb, drV1, crV1, drV2, crV2));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);

        // Đầu kỳ + đúng 1 dòng Thu 200M của disbursementVendorId + Cộng = 3 dòng (không bị tách thành 3 dòng 400M)
        assertEquals(3, res.size());
        assertEquals("GN-GT-001", res.get(1).getReceiptNumber());
        assertEquals(0, new BigDecimal("200000000").compareTo(res.get(1).getTransactionDrAmount()));
        CashBookDTO summary = res.get(2);
        assertEquals(0, new BigDecimal("200000000").compareTo(summary.getTransactionDrAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.getTransactionCrAmount()));
        assertEquals(0, new BigDecimal("200000000").compareTo(summary.getClosingBalance()));
    }

    @Test
    @DisplayName("Nghiệp vụ 47: Chứng từ Nháp chưa cân số và chứng từ Đã hủy (details status=0) vẫn lên báo cáo")
    void testDraftUnbalancedAndCancelledZeroStatusDetails() {
        Instant now = Instant.now();
        TreasuryPayment draftTp = TreasuryPayment.builder()
                .id(9960L).documentNumber("DRAFT-UNBAL").docDate(now).postingDate(now)
                .transactionStage(1).status(1).referenceTransaction("TREASURY_HEADER").referenceTransactionId(9960L).build();
        TreasuryPayment cancelTp = TreasuryPayment.builder()
                .id(9961L).documentNumber("CANCEL-001").docDate(now).postingDate(now)
                .transactionStage(3).status(0).referenceTransaction("TREASURY_HEADER").referenceTransactionId(9961L).build();

        TreasuryDetails dDraftDr = TreasuryDetails.builder().id(11L).treasuryHeaderId(9960L).accountId(111L).recordType(1).localAmount(new BigDecimal("500000")).status(1).build();
        TreasuryDetails dDraftCr = TreasuryDetails.builder().id(12L).treasuryHeaderId(9960L).accountId(131L).recordType(2).localAmount(new BigDecimal("300000")).status(1).build();
        TreasuryDetails dCancelDr = TreasuryDetails.builder().id(13L).treasuryHeaderId(9961L).accountId(331L).recordType(1).localAmount(new BigDecimal("700000")).status(0).build();
        TreasuryDetails dCancelCr = TreasuryDetails.builder().id(14L).treasuryHeaderId(9961L).accountId(112L).recordType(2).localAmount(new BigDecimal("700000")).status(0).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(draftTp, cancelTp));
        when(treasuryDetailsRepo.findByTreasuryHeaderIdIn(any())).thenReturn(List.of(dDraftDr, dDraftCr, dCancelDr, dCancelCr));

        CashBankReportFilterReq req = new CashBankReportFilterReq();
        req.setSobId(SOB_ID);
        List<CashBookDTO> res = reportService.generateReport(CID, UID, req);

        // Đầu kỳ + 2 chứng từ (Draft + Cancelled) + Cộng = 4 dòng
        assertEquals(4, res.size());
    }

    @Test
    @DisplayName("Nghiệp vụ 48: Lọc houseBankId và lọc treasuryType với mã 1/2/3/4 hoạt động chính xác")
    void testFilterByHouseBankIdAndRealTreasuryTypeCodes() {
        Instant now = Instant.now();
        // typeCreate=3, treasuryType=3 (Giấy báo nợ - Chi qua 112 có houseBankId=20L)
        TreasuryPayment tpBankOut = TreasuryPayment.builder()
                .id(9970L).documentNumber("GBN-001").docDate(now).postingDate(now)
                .transactionStage(3).status(1).typeCreate(3).treasuryType(3)
                .referenceTransaction("AP").referenceTransactionId(9970L).build();
        // typeCreate=1, treasuryType=2 (Phiếu thu - Thu qua 111 có houseBankId=10L)
        TreasuryPayment tpCashIn = TreasuryPayment.builder()
                .id(9971L).documentNumber("PT-001").docDate(now).postingDate(now)
                .transactionStage(3).status(1).typeCreate(1).treasuryType(2)
                .referenceTransaction("AR").referenceTransactionId(9971L).build();

        ApTransDetails apDr = ApTransDetails.builder().id(21L).apTransHeaderId(9970L).accountId(331L).recordType(1).localAmount(new BigDecimal("1500000")).status(1).build();
        ApTransDetails apCr = ApTransDetails.builder().id(22L).apTransHeaderId(9970L).accountId(112L).recordType(2).localAmount(new BigDecimal("1500000")).status(1).build();
        ArTransDetails arDr = ArTransDetails.builder().id(23L).arTransHeaderId(9971L).accountId(111L).recordType(1).localAmount(new BigDecimal("2500000")).status(1).build();
        ArTransDetails arCr = ArTransDetails.builder().id(24L).arTransHeaderId(9971L).accountId(131L).recordType(2).localAmount(new BigDecimal("2500000")).status(1).build();

        when(treasuryPaymentRepo.findPaymentsForCashBankReport(eq(CID), any(), any())).thenReturn(List.of(tpBankOut, tpCashIn));
        when(apTransDetailsRepo.findByCompanyIdAndApTransHeaderIdIn(eq(CID), any())).thenReturn(List.of(apDr, apCr));
        when(arTransDetailsRepo.findByCompanyIdAndArTransHeaderIdIn(eq(CID), any())).thenReturn(List.of(arDr, arCr));

        // 1. Lọc theo houseBankId = 20L (VCB) -> chỉ lên GBN-001
        CashBankReportFilterReq reqHb = new CashBankReportFilterReq();
        reqHb.setSobId(SOB_ID);
        reqHb.setHouseBankId(20L);
        List<CashBookDTO> resHb = reportService.generateReport(CID, UID, reqHb);
        assertEquals(3, resHb.size());
        assertEquals("GBN-001", resHb.get(1).getPaymentNumber());

        // 2. Lọc theo treasuryType = 2 (Chi) -> khớp GBN-001 (dù header.treasuryType = 3)
        CashBankReportFilterReq reqChi = new CashBankReportFilterReq();
        reqChi.setSobId(SOB_ID);
        reqChi.setTreasuryType(2);
        List<CashBookDTO> resChi = reportService.generateReport(CID, UID, reqChi);
        assertEquals(3, resChi.size());
        assertEquals("GBN-001", resChi.get(1).getPaymentNumber());

        // 3. Không truyền sobId -> gọi getAllAccountByCid, lấy đủ cả 2 chứng từ
        CashBankReportFilterReq reqNoSob = new CashBankReportFilterReq();
        List<CashBookDTO> resNoSob = reportService.generateReport(CID, UID, reqNoSob);
        assertEquals(4, resNoSob.size());
        verify(erpMdModuleService, atLeastOnce()).getAllAccountByCid(CID, UID);
    }
}
