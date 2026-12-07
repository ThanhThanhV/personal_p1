package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.EofficeAdvancePaymentDTO;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.request.CreateApTransHeaderDTO;
import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
import com.xdp.erp.accounting.service.ApTransHeaderService;
import com.xdp.erp.accounting.service.ArTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.share.dto.VendorDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.AutoFieldDetailDTO;
import com.xdp.md.sdk.dto.erp.ExchangeRateDTO;
import com.xdp.md.sdk.dto.erp.ProcessAutoGetAccountDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

/**
 * Sinh chứng từ dòng tiền (nháp) từ đề nghị nội bộ eoffice (advance_payment) đã duyệt.
 * <p>
 * Nhân viên chịu công nợ: người hưởng lợi "Trong công ty" (involve.type EMPLOYEE); "Ngoài công ty" (TEXT) thì lấy người
 * yêu cầu; hoàn ứng lấy theo đề nghị tạm ứng gốc. id nhân viên HCM -> uid tài khoản (userMappingId) -> NCC có
 * vendor.uidStaff = uid đó; khách hàng (khi cần thu) = khách hàng có customer.uidStaff = uid đó.
 * Hình thức thanh toán (involve.info.transferBank): banking = chuyển khoản -> Giấy báo nợ / có,
 * cash = tiền mặt -> Phiếu chi / thu.
 * <ul>
 *   <li><b>Tạm ứng (ADVANCE_INTERNAL)</b>: AP "Thanh toán" như màn không tích hoá đơn - Nợ TK tạm ứng theo từng dòng
 *   chi tiết, Có TK tiền. Cấu hình auto-field mã {@link #ADVANCE_CODE_TYPE}.</li>
 *   <li><b>Hoàn ứng (RETURN_INTERNAL)</b>: chênh lệch = tạm ứng (đề nghị gốc refId) - đã sử dụng (tổng totalAmountUsed).
 *   <ul>
 *     <li>&lt; 0: chi thêm cho nhân viên - AP "Thanh toán" trên Phiếu chi / Giấy báo nợ: Nợ TK tạm ứng / Có TK tiền;</li>
 *     <li>&gt; 0: nhân viên nộp lại - AR "Thu tiền khách hàng" trên Phiếu thu / Giấy báo có: Nợ TK tiền / Có TK tạm ứng
 *     (TK này phải là TK đối chiếu khách hàng);</li>
 *     <li>= 0: không phát sinh thu/chi.</li>
 *   </ul>
 *   Cấu hình auto-field mã {@link #RETURN_CODE_TYPE}, dòng chi thêm có đối tượng chức năng "thanh toán NCC",
 *   dòng thu lại có đối tượng chức năng "thu tiền khách hàng".</li>
 * </ul>
 * Tài khoản: dòng cấu hình auto-field -> sobId + loại giao dịch -> cấu hình tài khoản (bên Nợ / bên Có).
 * Vỏ treasury_payment lưu source_type (loại đề nghị) / source_id (id đề nghị) để không sinh trùng.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdvanceRequestAccountingService {

    public static final String TYPE_ADVANCE_INTERNAL = "ADVANCE_INTERNAL";
    public static final String TYPE_RETURN_INTERNAL = "RETURN_INTERNAL";
    /** Mã cấu hình tự tạo chứng từ (auto-field) bên MD */
    public static final String ADVANCE_CODE_TYPE = "ADVANCE_INTERNAL";
    public static final String RETURN_CODE_TYPE = "RETURN_INTERNAL";

    private static final int EOFFICE_STATUS_APPROVED = 1;
    /** involve.type: EMPLOYEE = người hưởng lợi trong công ty, TEXT = ngoài công ty (tên nhập tay) */
    private static final String INVOLVE_TYPE_EMPLOYEE = "EMPLOYEE";
    // treasury_payment.treasuryType (OBJECT_INCOME_EXPENSE bên FE)
    private static final int TREASURY_TYPE_PAYMENT = 1;   // Phiếu chi
    private static final int TREASURY_TYPE_RECEIPT = 2;   // Phiếu thu
    private static final int TREASURY_TYPE_DEBIT = 3;     // Giấy báo nợ
    private static final int TREASURY_TYPE_CREDIT = 4;    // Giấy báo có
    private static final int PAYMENT_METHOD_CASH = 1;
    private static final int PAYMENT_METHOD_TRANSFER = 2;
    // typeCreate trên màn dòng tiền: Thanh toán NCC (AP) = 3, Thu tiền khách hàng (AR) = 3
    private static final int TYPE_CREATE_OUTGOING_PAYMENT = 3;
    private static final int TYPE_CREATE_INCOMING_PAYMENT = 3;

    private final EofficeService eofficeService;
    private final ErpMdModuleService erpMdModuleService;
    private final ApTransHeaderService apTransHeaderService;
    private final ArTransHeaderService arTransHeaderService;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final TreasuryPaymentRepo treasuryPaymentRepo;

    /** Dữ liệu chung của một đề nghị dùng khi lập chứng từ. */
    private record Context(Long cid, String uid, Long requestId, String type, String code, String name,
                           EofficeAdvancePaymentDTO.Beneficiary involve, boolean transfer, Employee employee, String staffUid,
                           Long currencyId, BigDecimal exchangeRate, Long periodId, Instant now) {
        int paymentMethod() {
            return transfer ? PAYMENT_METHOD_TRANSFER : PAYMENT_METHOD_CASH;
        }
    }

    /** Nhân viên chịu công nợ: id nhân viên HCM + thông tin eoffice trả về; requester = lấy từ người yêu cầu. */
    private record Employee(String id, Map<String, Object> info, boolean requester) {
        String name() {
            return StringUtils.defaultIfBlank(employeeName(info), id);
        }

        String label() {
            return (requester ? "Người yêu cầu " : "Nhân viên ") + StringUtils.defaultString(name());
        }
    }

    /** Một dòng bên Nợ (tạm ứng / tiền) */
    private record Line(BigDecimal amount, String description) {
    }

    @Transactional
    public Map<String, Object> createFromAdvanceRequest(Long cid, String uid, Long requestId) {
        if (requestId == null) {
            throw new BusinessException("Thiếu advanceRequestId (id đề nghị tạm ứng / hoàn ứng)");
        }
        EofficeAdvancePaymentDTO request = eofficeService.getAdvancePayment(cid, uid, requestId);
        String code = StringUtils.defaultIfBlank(request.getCode(), String.valueOf(requestId));
        String type = request.getType();
        if (!TYPE_ADVANCE_INTERNAL.equals(type) && !TYPE_RETURN_INTERNAL.equals(type)) {
            throw new BusinessException("Đề nghị " + code + " không phải đề nghị tạm ứng / hoàn ứng nội bộ");
        }
        var existed = treasuryPaymentRepo.findFirstByCompanyIdAndSourceTypeAndSourceId(cid, type, requestId);
        if (existed.isPresent()) {
            throw new BusinessException("Đề nghị " + code + " đã được sinh chứng từ " + existed.get().getDocumentNumber());
        }
        if (!Objects.equals(request.getStatus(), EOFFICE_STATUS_APPROVED)) {
            throw new BusinessException("Đề nghị " + code + " chưa được phê duyệt");
        }
        var involve = request.getInvolve();
        if (involve == null) {
            throw new BusinessException("Đề nghị " + code + " chưa có thông tin người thụ hưởng");
        }
        // Người hưởng lợi "Ngoài công ty" (tên nhập tay, không có NCC / KH): công nợ ghi cho người yêu cầu (employeeOf)
        if (TYPE_ADVANCE_INTERNAL.equals(type)) {
            return createAdvance(context(cid, uid, requestId, request, code, employeeOf(request)));
        }
        // Hoàn ứng tất toán công nợ của đề nghị tạm ứng gốc nên lấy nhân viên chịu nợ của đề nghị gốc
        EofficeAdvancePaymentDTO parent = loadParentAdvance(cid, uid, request, code);
        Employee employee = parent != null ? employeeOf(parent) : employeeOf(request);
        return createReturn(context(cid, uid, requestId, request, code, employee), parent);
    }

    /** Đề nghị tạm ứng gốc (refId) của hoàn ứng; null nếu hoàn ứng không gắn đề nghị gốc. */
    private EofficeAdvancePaymentDTO loadParentAdvance(Long cid, String uid, EofficeAdvancePaymentDTO request, String code) {
        if (request.getRefId() == null) {
            return null;
        }
        var parent = eofficeService.getAdvancePayment(cid, uid, request.getRefId());
        String parentCode = StringUtils.defaultIfBlank(parent.getCode(), String.valueOf(request.getRefId()));
        if (!TYPE_ADVANCE_INTERNAL.equals(parent.getType())) {
            throw new BusinessException("Đề nghị gốc " + parentCode + " của hoàn ứng " + code + " không phải đề nghị tạm ứng nội bộ");
        }
        if (!Objects.equals(parent.getStatus(), EOFFICE_STATUS_APPROVED)) {
            throw new BusinessException("Đề nghị tạm ứng gốc " + parentCode + " của hoàn ứng " + code + " chưa được phê duyệt");
        }
        // Cả hai cùng là nhân viên trong công ty thì phải cùng người (đề nghị gốc ngoài công ty thì không so được)
        Employee parentEmployee = employeeOf(parent);
        Employee returnEmployee = employeeOf(request);
        if (!parentEmployee.requester() && !returnEmployee.requester()
                && StringUtils.isNumeric(parentEmployee.id()) && StringUtils.isNumeric(returnEmployee.id())
                && !parentEmployee.id().equals(returnEmployee.id())) {
            throw new BusinessException("Hoàn ứng " + code + " và đề nghị tạm ứng gốc " + parentCode + " khác người thụ hưởng");
        }
        return parent;
    }

    // ------------------------------------------------------------------ Tạm ứng

    private Map<String, Object> createAdvance(Context ctx) {
        var involve = ctx.involve();
        String description = "Tạm ứng theo đề nghị " + ctx.code() + suffix(ctx.name());
        // Dòng Nợ theo chi tiết đề nghị; không có chi tiết thì 1 dòng tổng
        List<Line> lines = new ArrayList<>();
        if (involve.getDetails() != null) {
            for (var detail : involve.getDetails()) {
                if (detail == null) {
                    continue;
                }
                BigDecimal amount = normalize(toBigDecimal(detail.get("totalAmount")));
                if (amount.signum() > 0) {
                    lines.add(new Line(amount, StringUtils.defaultIfBlank(Objects.toString(detail.get("content"), ""), description)));
                }
            }
        }
        BigDecimal total = sum(lines);
        // Số tiền đề nghị chi (eoffice lưu Double, có thể ra dạng 1.5E7)
        BigDecimal requestedAmount = normalize(positive(involve.getAmountPayment()) ? involve.getAmountPayment() : nz(involve.getTotalAmount()));
        if (total.signum() <= 0) {
            total = requestedAmount;
            lines = List.of(new Line(total, description));
        }
        if (total.signum() <= 0) {
            throw new BusinessException("Đề nghị " + ctx.code() + " có số tiền tạm ứng bằng 0");
        }
        if (requestedAmount.signum() > 0 && total.subtract(requestedAmount).abs().compareTo(new BigDecimal("0.01")) > 0) {
            throw new BusinessException("Đề nghị " + ctx.code() + ": tổng chi tiết (" + total.toPlainString()
                    + ") khác số tiền đề nghị (" + requestedAmount.toPlainString() + ")");
        }
        AutoFieldDetailDTO config = findConfig(ctx, ADVANCE_CODE_TYPE, Constants.FUNC_TYPE.vendor_outgoing_payment.v(), true);
        return createApPayment(ctx, config, lines, description);
    }

    // ------------------------------------------------------------------ Hoàn ứng

    private Map<String, Object> createReturn(Context ctx, EofficeAdvancePaymentDTO parent) {
        var involve = ctx.involve();
        BigDecimal advanced = advancedAmount(ctx, parent);
        BigDecimal used = BigDecimal.ZERO;
        if (involve.getDetails() != null) {
            for (var detail : involve.getDetails()) {
                if (detail != null) {
                    used = used.add(normalize(toBigDecimal(detail.get("totalAmountUsed"))));
                }
            }
        }
        if (used.signum() == 0 && positive(involve.getTotalAmountUsed())) {
            used = normalize(involve.getTotalAmountUsed());
        }
        BigDecimal diff = advanced.subtract(used);
        if (diff.abs().compareTo(new BigDecimal("0.01")) < 0) {
            throw new BusinessException("Đề nghị hoàn ứng " + ctx.code() + ": số đã sử dụng (" + used.toPlainString()
                    + ") bằng số tạm ứng, không phát sinh thu / chi");
        }

        Map<String, Object> result;
        if (diff.signum() < 0) {
            // Dùng nhiều hơn tạm ứng: chi thêm cho nhân viên
            String description = "Chi bổ sung hoàn ứng theo đề nghị " + ctx.code() + suffix(ctx.name());
            AutoFieldDetailDTO config = findConfig(ctx, RETURN_CODE_TYPE, Constants.FUNC_TYPE.vendor_outgoing_payment.v(), false);
            result = createApPayment(ctx, config, List.of(new Line(diff.negate(), description)), description);
        } else {
            // Dùng ít hơn tạm ứng: nhân viên nộp lại phần thừa
            String description = "Thu hoàn ứng theo đề nghị " + ctx.code() + suffix(ctx.name());
            AutoFieldDetailDTO config = findConfig(ctx, RETURN_CODE_TYPE, Constants.FUNC_TYPE.customer_incoming_payment.v(), false);
            result = createArReceipt(ctx, config, diff, description);
        }
        result.put("advancedAmount", advanced);
        result.put("usedAmount", used);
        result.put("differenceAmount", diff);
        return result;
    }

    /**
     * Số tạm ứng, cùng thứ tự eoffice dùng khi in hoàn ứng: số đã chi của đề nghị tạm ứng gốc (refId); không có đề
     * nghị gốc thì tổng price của info.history; sau đó tổng tạm ứng ghi trên hoàn ứng.
     */
    private BigDecimal advancedAmount(Context ctx, EofficeAdvancePaymentDTO parent) {
        var involve = ctx.involve();
        if (parent != null) {
            var parentInvolve = parent.getInvolve();
            if (parentInvolve != null) {
                BigDecimal amount = positive(parentInvolve.getAmountPayment()) ? parentInvolve.getAmountPayment() : nz(parentInvolve.getTotalAmount());
                if (amount.signum() > 0) {
                    return normalize(amount);
                }
            }
        }
        Object history = involve.getInfo() == null ? null : involve.getInfo().get("history");
        if (history instanceof Collection<?> rows) {
            BigDecimal total = BigDecimal.ZERO;
            for (Object row : rows) {
                if (row instanceof Map<?, ?> map) {
                    total = total.add(normalize(toBigDecimal(map.get("price"))));
                }
            }
            if (total.signum() > 0) {
                return total;
            }
        }
        if (positive(involve.getTotalAmount())) {
            return normalize(involve.getTotalAmount());
        }
        BigDecimal total = BigDecimal.ZERO;
        if (involve.getDetails() != null) {
            for (var detail : involve.getDetails()) {
                if (detail != null) {
                    total = total.add(normalize(toBigDecimal(detail.get("totalAmount"))));
                }
            }
        }
        if (total.signum() <= 0) {
            throw new BusinessException("Không xác định được số tạm ứng của đề nghị hoàn ứng " + ctx.code());
        }
        return total;
    }

    // ------------------------------------------------------------------ Lập chứng từ

    /**
     * AP "Thanh toán" như màn không tích hoá đơn (isClearing = false): Nợ TK tạm ứng (bên Nợ cấu hình, phải là TK
     * đối chiếu NCC) theo từng dòng, Có TK tiền (bên Có cấu hình); vỏ Phiếu chi / Giấy báo nợ.
     */
    private Map<String, Object> createApPayment(Context ctx, AutoFieldDetailDTO config, List<Line> debitLines, String description) {
        var accounts = erpMdModuleService.processGetTransCoaBySobIdAndTransactionTypeId(ctx.cid(), ctx.uid(), config.getSobId(), config.getTransactionTypeId());
        var advanceAccount = account(accounts, Constants.TRANSACTION_RECORD_TYPE_DEBIT, "bên Nợ (tài khoản tạm ứng)");
        var moneyAccount = account(accounts, Constants.TRANSACTION_RECORD_TYPE_CREDIT, "bên Có (tài khoản tiền)");
        // Chứng từ AP bắt buộc có tài khoản đối chiếu NCC (recon_account_type = 3, xem ApTransHeaderService.create)
        var reconIds = apTransHeaderRepo.checkCreateAPByAccountId(List.of(advanceAccount.getId()));
        if (reconIds == null || reconIds.isEmpty()) {
            throw new BusinessException("Tài khoản tạm ứng " + StringUtils.defaultString(advanceAccount.getAccountCode())
                    + " (bên Nợ của cấu hình loại giao dịch) chưa được khai báo là tài khoản đối chiếu nhà cung cấp");
        }
        VendorDTO vendor = resolveEmployeeVendor(ctx.cid(), ctx.uid(), ctx.employee(), ctx.staffUid());
        Long vendorId = vendor.getId();

        // Số tiền quy đổi làm tròn từng dòng như AP lưu; dòng Có = tổng các dòng Nợ đã làm tròn để luôn cân
        List<ApTransDetailDTO> items = new ArrayList<>();
        BigDecimal totalLocal = BigDecimal.ZERO;
        for (Line line : debitLines) {
            BigDecimal local = toLocal(line.amount(), ctx.exchangeRate());
            totalLocal = totalLocal.add(local);
            items.add(apLine(advanceAccount.getId(), vendorId, Constants.TRANSACTION_RECORD_TYPE_DEBIT, line.amount(), local, line.description()));
        }
        BigDecimal total = sum(debitLines);
        items.add(apLine(moneyAccount.getId(), vendorId, Constants.TRANSACTION_RECORD_TYPE_CREDIT, total, totalLocal, description));
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setIndexItem(i + 1);
        }

        var header = new CreateApTransHeaderDTO();
        header.setApDocType(Constants.AP_DOC_TYPE.outGoingPayment.v());
        header.setTransactionTypeId(config.getTransactionTypeId());
        header.setSobId(config.getSobId());
        header.setDocumentTypeId(config.getDocumentTypeId());
        header.setModuleId(config.getModuleId() != null ? config.getModuleId() : Constants.MODULE_ID.AP.v());
        header.setInvoiceFormatId(config.getInvoiceFormatId());
        header.setPrintFormatId(config.getPrintFormatId());
        header.setVendorId(vendorId);
        header.setFromCurrencyId(ctx.currencyId());
        header.setExchangeRate(ctx.exchangeRate());
        header.setPaymentMethod((long) ctx.paymentMethod());
        header.setDescription(description);
        header.setReferenceDocument(ctx.code());
        header.setProcessInstanceName(description);
        header.setPostingDate(ctx.now());
        header.setDocDate(ctx.now());
        header.setPeriodId(ctx.periodId());
        header.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        header.setCancelStatus(Constants.CANCEL_STATUS_NORMAL);
        header.setIsPaymentBlock(false);
        header.setIsClearing(false);
        header.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        header.setDebitAmount(totalLocal);
        header.setCreditAmount(totalLocal);
        header.setItems(items);
        ApTransHeaderDTO payment = apTransHeaderService.create(ctx.cid(), ctx.uid(), header);

        var involve = ctx.involve();
        TreasuryPayment shell = TreasuryPayment.builder()
                .typeCreate(TYPE_CREATE_OUTGOING_PAYMENT)
                .treasuryType(ctx.transfer() ? TREASURY_TYPE_DEBIT : TREASURY_TYPE_PAYMENT)
                .referenceTransaction("AP")
                .referenceTransactionId(payment.getId())
                .documentNumber(payment.getDocumentNumber())
                .docDate(payment.getDocDate() != null ? payment.getDocDate() : ctx.now())
                .postingDate(payment.getPostingDate() != null ? payment.getPostingDate() : ctx.now())
                .vendorId(vendorId)
                .description(description)
                .transactionAmount(total)
                .localAmount(totalLocal)
                .transactionTypeId(config.getTransactionTypeId())
                // Người nhận tiền là nhân viên
                .receiverName(StringUtils.defaultIfBlank(recipientName(involve), ctx.employee().name()))
                .receiveAccountNumber(ctx.transfer() ? involve.getBankAccountNo() : null)
                .receiveBankName(ctx.transfer() ? bankName(involve) : null)
                .build();
        shell = saveShell(ctx, shell);

        Map<String, Object> result = result(ctx, shell);
        result.put("apTransHeaderId", payment.getId());
        result.put("vendorId", vendorId);
        result.put("vendorCode", vendor.getVendorCode());
        result.put("amount", total);
        return result;
    }

    /**
     * AR "Thu tiền khách hàng" như màn không tích hoá đơn: Nợ TK tiền (bên Nợ cấu hình), Có TK tạm ứng (bên Có cấu
     * hình, phải là TK đối chiếu khách hàng); vỏ Phiếu thu / Giấy báo có.
     */
    private Map<String, Object> createArReceipt(Context ctx, AutoFieldDetailDTO config, BigDecimal amount, String description) {
        Long customerId = erpMdModuleService.findCustomerIdByUidStaff(ctx.cid(), ctx.uid(), ctx.staffUid());
        if (customerId == null) {
            throw new BusinessException(ctx.employee().label()
                    + " chưa được khai báo khách hàng (uidStaff) bên danh mục khách hàng / Đối tác");
        }
        var accounts = erpMdModuleService.processGetTransCoaBySobIdAndTransactionTypeId(ctx.cid(), ctx.uid(), config.getSobId(), config.getTransactionTypeId());
        var moneyAccount = account(accounts, Constants.TRANSACTION_RECORD_TYPE_DEBIT, "bên Nợ (tài khoản tiền)");
        var advanceAccount = account(accounts, Constants.TRANSACTION_RECORD_TYPE_CREDIT, "bên Có (tài khoản tạm ứng)");
        // Chứng từ AR bắt buộc có tài khoản đối chiếu khách hàng (recon_account_type = 2, xem ArTransHeaderService.create)
        var reconIds = arTransHeaderRepo.checkCreateAPByAccountId(List.of(advanceAccount.getId()));
        if (reconIds == null || reconIds.isEmpty()) {
            throw new BusinessException("Tài khoản " + StringUtils.defaultString(advanceAccount.getAccountCode())
                    + " (bên Có của cấu hình loại giao dịch thu hoàn ứng) chưa được khai báo là tài khoản đối chiếu khách hàng");
        }

        BigDecimal local = toLocal(amount, ctx.exchangeRate());
        List<ArTransDetailsDTO> items = new ArrayList<>();
        items.add(arLine(moneyAccount.getId(), customerId, Constants.TRANSACTION_RECORD_TYPE_DEBIT, amount, local, description));
        items.add(arLine(advanceAccount.getId(), customerId, Constants.TRANSACTION_RECORD_TYPE_CREDIT, amount, local, description));
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setIndexItem(i + 1);
        }

        var header = new CreateArTransHeaderDTO();
        header.setArDocType(Constants.AR_DOC_TYPE.incomingPayment.v());
        header.setTransactionTypeId(config.getTransactionTypeId());
        header.setSobId(config.getSobId());
        header.setDocumentTypeId(config.getDocumentTypeId());
        header.setModuleId(config.getModuleId() != null ? config.getModuleId() : Constants.MODULE_ID.AR.v());
        header.setInvoiceFormatId(config.getInvoiceFormatId());
        header.setPrintFormatId(config.getPrintFormatId());
        header.setCustomerId(customerId);
        header.setFromCurrencyId(ctx.currencyId());
        header.setExchangeRate(ctx.exchangeRate());
        header.setPaymentMethod((long) ctx.paymentMethod());
        header.setDescription(description);
        header.setReferenceDocument(ctx.code());
        header.setProcessInstanceName(description);
        header.setPostingDate(ctx.now());
        header.setDocDate(ctx.now());
        header.setPeriodId(ctx.periodId());
        header.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        header.setCancelStatus(Constants.CANCEL_STATUS_NORMAL);
        header.setIsClearing(false);
        header.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        header.setDebitAmount(local);
        header.setCreditAmount(local);
        header.setItems(items);
        ArTransHeaderDTO receipt = arTransHeaderService.create(ctx.cid(), ctx.uid(), header);

        var involve = ctx.involve();
        TreasuryPayment shell = TreasuryPayment.builder()
                .typeCreate(TYPE_CREATE_INCOMING_PAYMENT)
                .treasuryType(ctx.transfer() ? TREASURY_TYPE_CREDIT : TREASURY_TYPE_RECEIPT)
                .referenceTransaction("AR")
                .referenceTransactionId(receipt.getId())
                .documentNumber(receipt.getDocumentNumber())
                .docDate(receipt.getDocDate() != null ? receipt.getDocDate() : ctx.now())
                .postingDate(receipt.getPostingDate() != null ? receipt.getPostingDate() : ctx.now())
                .customerId(customerId)
                .description(description)
                .transactionAmount(amount)
                .localAmount(local)
                .transactionTypeId(config.getTransactionTypeId())
                // Người nộp tiền là nhân viên
                .senderName(StringUtils.defaultIfBlank(recipientName(involve), ctx.employee().name()))
                .paymentAccountNumber(ctx.transfer() ? involve.getBankAccountNo() : null)
                .paymentBankName(ctx.transfer() ? bankName(involve) : null)
                .build();
        shell = saveShell(ctx, shell);

        Map<String, Object> result = result(ctx, shell);
        result.put("arTransHeaderId", receipt.getId());
        result.put("customerId", customerId);
        result.put("amount", amount);
        return result;
    }

    /** Trường chung của vỏ phiếu + lưu; unique index (company_id, source_type, source_id) chặn request chạy song song. */
    private TreasuryPayment saveShell(Context ctx, TreasuryPayment shell) {
        shell.setCurrencyId(ctx.currencyId());
        shell.setPaymentMethod((long) ctx.paymentMethod());
        shell.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        shell.setType("TREASURY_HEADER");
        shell.setReferenceNumber(ctx.code());
        shell.setSourceType(ctx.type());
        shell.setSourceId(ctx.requestId());
        shell.setCompanyId(ctx.cid());
        shell.setStatus(Constants.ENTITY_ACTIVE);
        shell.setCreateBy(ctx.uid());
        shell.setUpdateBy(ctx.uid());
        shell.setCreateDate(ctx.now());
        shell.setModifiedDate(ctx.now());
        try {
            return treasuryPaymentRepo.saveAndFlush(shell);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException("Đề nghị " + ctx.code() + " đang được / đã được sinh chứng từ");
        }
    }

    private static Map<String, Object> result(Context ctx, TreasuryPayment shell) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("treasuryPaymentId", shell.getId());
        result.put("treasuryType", shell.getTreasuryType());
        result.put("typeCreate", shell.getTypeCreate());
        result.put("referenceTransaction", shell.getReferenceTransaction());
        result.put("documentNumber", shell.getDocumentNumber());
        result.put("advanceRequestId", ctx.requestId());
        result.put("advanceRequestCode", ctx.code());
        result.put("advanceRequestType", ctx.type());
        return result;
    }

    // ------------------------------------------------------------------ Dữ liệu chung

    private Context context(Long cid, String uid, Long requestId, EofficeAdvancePaymentDTO request, String code,
                            Employee employee) {
        var involve = request.getInvolve();
        String transferBank = involve.getInfo() == null ? null : Objects.toString(involve.getInfo().get("transferBank"), null);
        boolean transfer;
        if ("banking".equalsIgnoreCase(transferBank)) {
            transfer = true;
        } else if ("cash".equalsIgnoreCase(transferBank)) {
            transfer = false;
        } else {
            throw new BusinessException("Đề nghị " + code + " chưa chọn hình thức thanh toán (chuyển khoản / tiền mặt)");
        }
        String staffUid = resolveStaffUid(cid, uid, employee, code);
        // NCC chỉ bắt buộc ở nhánh chi (AP); nhánh thu hoàn ứng chỉ cần khách hàng của nhân viên

        String currencyCode = StringUtils.defaultIfBlank(involve.getCurrencyType(), "VND");
        var currency = erpMdModuleService.getCurrencyByCode(cid, uid, currencyCode);
        if (currency == null || currency.getId() == null) {
            throw new BusinessException("Không tìm thấy loại tiền " + currencyCode + " trong danh mục");
        }
        Instant now = Instant.now();
        BigDecimal exchangeRate = resolveExchangeRate(cid, uid, currency.getId(), currencyCode, now);
        var period = erpMdModuleService.getPeriodByDate(cid, uid, now);
        if (period == null || period.getId() == null) {
            throw new BusinessException("Không tìm thấy kỳ kế toán cho ngày hiện tại");
        }
        return new Context(cid, uid, requestId, request.getType(), code, request.getName(), involve, transfer, employee, staffUid,
                currency.getId(), exchangeRate, period.getId(), now);
    }

    /**
     * Nhân viên chịu công nợ tạm ứng: người hưởng lợi "Trong công ty" (involve.type EMPLOYEE, trống coi như EMPLOYEE
     * như eoffice); người hưởng lợi "Ngoài công ty" (TEXT - tên nhập tay) thì lấy người yêu cầu.
     */
    private static Employee employeeOf(EofficeAdvancePaymentDTO request) {
        var involve = request.getInvolve();
        if (involve != null && (StringUtils.isBlank(involve.getType())
                || INVOLVE_TYPE_EMPLOYEE.equalsIgnoreCase(involve.getType().trim()))) {
            return new Employee(StringUtils.trimToNull(involve.getInvolveId()), involve.getInvolveInfo(), false);
        }
        return new Employee(StringUtils.trimToNull(request.getRequester()), request.getRequesterInfo(), true);
    }

    /** id nhân viên HCM -> uid tài khoản (userMappingId, lấy từ thông tin nhân viên eoffice trả về, thiếu thì hỏi MD). */
    private String resolveStaffUid(Long cid, String uid, Employee employee, String code) {
        String staffUid = employee.info() == null ? null
                : StringUtils.trimToNull(Objects.toString(employee.info().get("userMappingId"), null));
        if (staffUid == null) {
            Long employeeId;
            try {
                employeeId = Long.valueOf(StringUtils.trimToEmpty(employee.id()));
            } catch (NumberFormatException e) {
                throw new BusinessException((employee.requester() ? "Người yêu cầu" : "Người thụ hưởng")
                        + " của đề nghị " + code + " không phải nhân viên");
            }
            staffUid = erpMdModuleService.getEmployeeUserMappingId(cid, uid, employeeId);
        }
        if (staffUid == null) {
            throw new BusinessException(employee.label() + " chưa được gắn tài khoản người dùng");
        }
        return staffUid;
    }

    /** NCC có uidStaff = uid tài khoản của nhân viên. */
    private VendorDTO resolveEmployeeVendor(Long cid, String uid, Employee employee, String staffUid) {
        VendorDTO vendor = erpMdModuleService.findVendorByUidStaff(cid, uid, staffUid);
        if (vendor == null || vendor.getId() == null) {
            throw new BusinessException(employee.label() + " chưa được khai báo nhà cung cấp (uidStaff) bên danh mục NCC");
        }
        return vendor;
    }

    /**
     * Dòng cấu hình auto-field trong năm tài chính hiện tại, đúng đối tượng chức năng và hình thức thanh toán
     * (ưu tiên dòng đúng hình thức, sau đó dòng không khai báo hình thức).
     *
     * @param allowNoTarget cho phép dòng không khai báo đối tượng chức năng (chỉ khi mã cấu hình chỉ dùng một chiều)
     */
    private AutoFieldDetailDTO findConfig(Context ctx, String codeType, Integer functionalTarget, boolean allowNoTarget) {
        var autoField = erpMdModuleService.getByCodeType(ctx.cid(), ctx.uid(), codeType);
        Instant now = ctx.now();
        var candidates = autoField == null || autoField.getItems() == null ? List.<AutoFieldDetailDTO>of() : autoField.getItems().stream()
                .filter(x -> x.getFiscalYearStartDate() != null && x.getFiscalYearEndDate() != null
                        && !x.getFiscalYearStartDate().isAfter(now) && !x.getFiscalYearEndDate().isBefore(now))
                .filter(x -> x.getFunctionalTarget() == null
                        ? allowNoTarget
                        : functionalTarget.equals(x.getFunctionalTarget().intValue()))
                .toList();
        int paymentMethod = ctx.paymentMethod();
        String targetName = Constants.FUNC_TYPE.customer_incoming_payment.v().equals(functionalTarget)
                ? "thu tiền khách hàng" : "thanh toán nhà cung cấp";
        return candidates.stream().filter(x -> Objects.equals(x.getPaymentMethod(), paymentMethod)).findFirst()
                .or(() -> candidates.stream().filter(x -> x.getPaymentMethod() == null).findFirst())
                .orElseThrow(() -> new BusinessException("Chưa cấu hình tự tạo chứng từ '" + codeType + "' (đối tượng chức năng "
                        + targetName + ", hình thức " + (paymentMethod == PAYMENT_METHOD_CASH ? "tiền mặt" : "chuyển khoản")
                        + ") trong năm tài chính hiện tại"));
    }

    private static ProcessAutoGetAccountDTO account(List<ProcessAutoGetAccountDTO> accounts, Integer side, String label) {
        return (accounts == null ? List.<ProcessAutoGetAccountDTO>of() : accounts).stream()
                .filter(x -> Objects.equals(x.getAccountRefType(), side))
                .findFirst()
                .orElseThrow(() -> new BusinessException("Cấu hình tài khoản của loại giao dịch chưa khai báo tài khoản " + label));
    }

    private BigDecimal resolveExchangeRate(Long cid, String uid, Long currencyId, String currencyCode, Instant now) {
        var base = erpMdModuleService.getBaseExchangeRate(cid, uid);
        if (base == null || base.getFromCurrency() == null || Objects.equals(base.getFromCurrency(), currencyId)) {
            return BigDecimal.ONE;
        }
        var rates = erpMdModuleService.getExchangeRateByCurrencyIds(cid, uid, List.of(currencyId));
        return (rates == null ? List.<ExchangeRateDTO>of() : rates).stream()
                .filter(x -> Objects.equals(x.getFromCurrency(), currencyId) && x.getExchangeRate() != null)
                .filter(x -> x.getEffectiveDate() == null || !x.getEffectiveDate().isAfter(now))
                .max(Comparator.comparing(x -> x.getEffectiveDate() == null ? Instant.EPOCH : x.getEffectiveDate()))
                .map(ExchangeRateDTO::getExchangeRate)
                .orElseThrow(() -> new BusinessException("Chưa khai báo tỷ giá cho loại tiền " + currencyCode));
    }

    /** Dòng nhập tay như emptyItem của màn Thanh toán (VendorOutgoingPaymentDetail). */
    private static ApTransDetailDTO apLine(Long accountId, Long vendorId, Integer recordType, BigDecimal baseAmount,
                                           BigDecimal localAmount, String description) {
        var line = new ApTransDetailDTO();
        line.setAccountId(accountId);
        line.setVendorId(vendorId);
        line.setRecordType(recordType);
        line.setBaseAmount(baseAmount);
        line.setLocalAmount(localAmount);
        line.setDescription(description);
        line.setReferenceItemId(null);
        line.setIsMoney(false);
        line.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
        line.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
        return line;
    }

    /** Dòng nhập tay của màn Thu tiền khách hàng (không tích hoá đơn). */
    private static ArTransDetailsDTO arLine(Long accountId, Long customerId, Integer recordType, BigDecimal baseAmount,
                                            BigDecimal localAmount, String description) {
        var line = new ArTransDetailsDTO();
        line.setAccountId(accountId);
        line.setCustomerId(customerId);
        line.setRecordType(recordType);
        line.setBaseAmount(baseAmount);
        line.setLocalAmount(localAmount);
        line.setDescription(description);
        line.setReferenceItemId(null);
        line.setIsMoney(false);
        line.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
        line.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
        return line;
    }

    /** Người nhận / nộp tiền thực tế: nhân viên trong công ty, hoặc họ tên nhập tay (involveId) khi ngoài công ty. */
    private static String recipientName(EofficeAdvancePaymentDTO.Beneficiary involve) {
        String name = employeeName(involve.getInvolveInfo());
        if (name == null && StringUtils.isNotBlank(involve.getType())
                && !INVOLVE_TYPE_EMPLOYEE.equalsIgnoreCase(involve.getType().trim())) {
            name = StringUtils.trimToNull(involve.getInvolveId());
        }
        if (name == null && involve.getInfo() != null && involve.getInfo().get("surrogate") != null) {
            name = StringUtils.trimToNull(involve.getInfo().get("surrogate").toString());
        }
        return name;
    }

    private static String employeeName(Map<String, Object> info) {
        if (info != null) {
            for (String key : List.of("fullName", "name", "employeeName")) {
                Object v = info.get(key);
                if (v != null && StringUtils.isNotBlank(v.toString())) {
                    return v.toString();
                }
            }
        }
        return null;
    }

    private static String bankName(EofficeAdvancePaymentDTO.Beneficiary involve) {
        return involve.getBankInfo() == null ? involve.getBank()
                : StringUtils.defaultIfBlank(Objects.toString(involve.getBankInfo().get("name"), null), involve.getBank());
    }

    private static String suffix(String name) {
        return StringUtils.isBlank(name) ? "" : " - " + name;
    }

    private static BigDecimal toLocal(BigDecimal amount, BigDecimal exchangeRate) {
        return amount.multiply(exchangeRate).setScale(0, RoundingMode.HALF_UP);
    }

    private static BigDecimal sum(List<Line> lines) {
        return lines.stream().map(Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static boolean positive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    private static BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    /** 1.5E7 -> 15000000 (tránh scale âm khi lưu / so sánh / hiển thị). */
    private static BigDecimal normalize(BigDecimal value) {
        return value.scale() < 0 ? value.setScale(0) : value;
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
