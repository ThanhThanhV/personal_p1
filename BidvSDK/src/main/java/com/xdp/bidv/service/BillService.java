package com.xdp.bidv.service;

import com.xdp.bidv.model.LogBankTrans;
import com.xdp.bidv.repo.LogBankTransRepo;
import com.xdp.bidv.request.GetBillRequest;
import com.xdp.bidv.request.PayBillRequest;
import com.xdp.bidv.response.GetBillResponse;
import com.xdp.bidv.response.PayBillResponse;
import com.xdp.erp.accounting.model.TreasuryHeader;
import com.xdp.erp.accounting.repo.TreasuryHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.md.share.dto.CustomerDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantManager;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.codec.digest.HmacUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.Objects;
import java.util.Optional;

@Service
@Slf4j
public class BillService {
    @Value("${nspace.service.vietqr.secretcode}")
    private String secretCode;

    @Value("${nspace.service.vietqr.cid}")
    private Long companyId;

    @Value("${nspace.sync-handle:${applicationName}}")
    private String service;
    final TenantManager tm;
    private final ErpMdModuleService erpMdModuleService;
    private final LogBankTransRepo logBankTransRepo;
    private final TreasuryHeaderRepo treasuryHeaderRepo;

    public BillService(TenantManager tm, ErpMdModuleService erpMdModuleService, LogBankTransRepo logBankTransRepo, TreasuryHeaderRepo treasuryHeaderRepo) {
        this.tm = tm;
        this.erpMdModuleService = erpMdModuleService;
        this.logBankTransRepo = logBankTransRepo;
        this.treasuryHeaderRepo = treasuryHeaderRepo;
    }


    @Transactional
    public GetBillResponse getBill(GetBillRequest request) {
        Long cid = this.companyId;
        try {
            tm.setCurrentTenant(String.valueOf(companyId));
        } catch (Exception e) {
            throw new BusinessException("not found tenant");
        }
        try {
            if (request.getBill_id() == null || request.getService_id() == null || request.getChecksum() == null) {
                return GetBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.MISSING_PARAMETER.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.MISSING_PARAMETER.getMessage())
                        .build();
            }

            String payload = secretCode + request.getBill_id() + request.getService_id();
            byte[] hmac = HmacUtils.hmacSha256(secretCode, payload);
            String checksumCalc = Base64.encodeBase64String(hmac);

            if (!checksumCalc.equals(request.getChecksum())) {
                return GetBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.INVALID_CHECKSUM.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.INVALID_CHECKSUM.getMessage())
                        .build();
            }
            log.info("Get bill request: bill_id={}, service_id={}, cid={}", request.getBill_id(), request.getService_id(), cid);
            Optional<TreasuryHeader> invoiceOpt = treasuryHeaderRepo.findByBillAndCompanyId(request.getBill_id(), cid);
            if (invoiceOpt.isEmpty()) {
                return GetBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.BILL_NOT_FOUND.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.BILL_NOT_FOUND.getMessage())
                        .build();
            }
            String customerName = ""; // Lấy từ bảng liên quan nếu có
            String customerAddr = ""; // Lấy từ bảng liên quan nếu có
            String customerId = invoiceOpt.get().getCustomerId().toString();
            CustomerDTO customerDTO = erpMdModuleService.getCustomerById(companyId, "system", invoiceOpt.get().getCustomerId());
            if (customerDTO != null) {
                customerName = customerDTO.getCustomerName();
                customerAddr = customerDTO.getAddress1();
            }
            TreasuryHeader invoice = invoiceOpt.get();
            Integer type = invoice.getBillType();
            Long amount = invoice.getTotalAmount() != null ? invoice.getTotalAmount().longValue() : 0L;
            return GetBillResponse.builder()
                    .result_code(ConstantsAccounting.ErrorCode.SUCCESS.getCode())
                    .result_desc(ConstantsAccounting.ErrorCode.SUCCESS.getMessage())
                    .service_profile(service)
                    .customer_id(customerId)
                    .customer_name(customerName)
                    .customer_addr(customerAddr)
                    .type(type)
                    .bill_id(invoice.getBill())
                    .amount(amount)
                    .remark(customerId + " - Mô tả hóa đơn - " + invoice.getBill())
                    .build();

        } catch (Exception e) {
            return GetBillResponse.builder()
                    .result_code(ConstantsAccounting.ErrorCode.INTERNAL_ERROR.getCode())
                    .result_desc(ConstantsAccounting.ErrorCode.INTERNAL_ERROR.getMessage())
                    .build();
        }
    }

    @Transactional
    public PayBillResponse payBill(PayBillRequest request) {
        Long cid = this.companyId;
        try {
            tm.setCurrentTenant(String.valueOf(companyId));
        } catch (Exception e) {
            throw new BusinessException("not found tenant");
        }

        try {
            if (request.getTrans_id() == null || request.getTrans_date() == null ||
                    request.getService_id() == null || request.getCustomer_id() == null ||
                    request.getBill_id() == null || request.getAmount() == null || request.getChecksum() == null) {
                return PayBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.MISSING_PARAMETER.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.MISSING_PARAMETER.getMessage())
                        .build();
            }

            String payload = secretCode + request.getTrans_id() + request.getAmount();
            byte[] hmac = HmacUtils.hmacSha256(secretCode, payload);
            String checksumCalc = Base64.encodeBase64String(hmac);

            if (!checksumCalc.equals(request.getChecksum())) {
                return PayBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.INVALID_CHECKSUM.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.INVALID_CHECKSUM.getMessage())
                        .build();
            }

            Optional<TreasuryHeader> invoiceOpt = treasuryHeaderRepo.findByBillAndCompanyId(request.getBill_id(), cid);
            if (invoiceOpt.isEmpty()) {
                return PayBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.BILL_NOT_FOUND.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.BILL_NOT_FOUND.getMessage())
                        .build();
            }
            TreasuryHeader invoice = invoiceOpt.get();
            var amountTotalPayment = invoice.getTotalAmount();
            Long billAmount = amountTotalPayment.longValue();
            // Kiểm tra số tiền (nếu có trường paidAmount hoặc amount)
            Long reqAmount = request.getAmount();

            LogBankTrans logBankTrans = LogBankTrans.builder()
                    .companyId(cid)
                    .transId(request.getTrans_id())
                    .transDate(request.getTrans_date())
                    .serviceId(request.getService_id())
                    .customerId(request.getCustomer_id())
                    .billId(request.getBill_id())
                    .amount(request.getAmount())
                    .createBy("system")
                    .createDate(new Date())
                    .modifiedDate(new Date())
                    .updateBy("system")
                    .build();
            logBankTransRepo.save(logBankTrans);

            if (!billAmount.equals(reqAmount)) {
                return PayBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.AMOUNT_NOT_MATCH.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.AMOUNT_NOT_MATCH.getMessage())
                        .build();
            }
            if (invoice.getBillType() != null && !Objects.equals(invoice.getBillType(), Constants.ENTITY_ACTIVE)) {
                return PayBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.BILL_ALREADY_PAID.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.BILL_ALREADY_PAID.getMessage())
                        .build();
            }
            invoice.setBillType(Constants.ENTITY_ACTIVE);
            treasuryHeaderRepo.save(invoice);
            return PayBillResponse.builder()
                    .result_code(ConstantsAccounting.ErrorCode.SUCCESS.getCode())
                    .result_desc(ConstantsAccounting.ErrorCode.SUCCESS.getMessage())
                    .build();

        } catch (Exception e) {
            return PayBillResponse.builder()
                    .result_code(ConstantsAccounting.ErrorCode.INTERNAL_ERROR.getCode())
                    .result_desc(ConstantsAccounting.ErrorCode.INTERNAL_ERROR.getMessage())
                    .build();
        }
    }
}