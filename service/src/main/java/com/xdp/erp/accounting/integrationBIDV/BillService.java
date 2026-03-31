package com.xdp.erp.accounting.integrationBIDV;

import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.md.share.utils.Constants;
import jakarta.transaction.Transactional;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.codec.digest.HmacUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@Transactional
public class BillService {
    @Value("${nspace.service.vietqr.secretcode}")
    private String secretCode;

    @Value("${nspace.service.vietqr.cid}")
    private Long companyId;

    @Value("${nspace.sync-handle:${applicationName}}")
    private String service;
    private final InvoiceRepo invoiceRepository;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ApTransDetailsRepo apTransDetailsRepo;
    private final ArTransDetailsRepo arTransDetailsRepo;

    public BillService(InvoiceRepo invoiceRepository, ArTransHeaderRepo arTransHeaderRepo, ApTransHeaderRepo apTransHeaderRepo, ApTransDetailsRepo apTransDetailsRepo, ArTransDetailsRepo arTransDetailsRepo) {
        this.invoiceRepository = invoiceRepository;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.arTransDetailsRepo = arTransDetailsRepo;
    }

    public GetBillResponse getBill( GetBillRequest request) {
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

            Optional<Invoice> invoiceOpt = invoiceRepository.findByInvoiceNumber(request.getBill_id());
            if (invoiceOpt.isEmpty()) {
                return GetBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.BILL_NOT_FOUND.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.BILL_NOT_FOUND.getMessage())
                        .build();
            }
            Invoice invoice = invoiceOpt.get();
            String customerId = invoice.getPartnerIssueId() != null ? invoice.getPartnerIssueId().toString() : "";
            String customerName = ""; // Lấy từ bảng liên quan nếu có
            String customerAddr = ""; // Lấy từ bảng liên quan nếu có
            String type = invoice.getType();
            var amountTotalPayment = BigDecimal.ZERO;
            if (Objects.equals(invoice.getSrcApp(), Constants.MODULE_ID.AP.v())) {
                ApTransHeader apTransHeader = apTransHeaderRepo.findByCompanyIdAndId(companyId, invoice.getTransHeaderId()).orElse(null);
                if (apTransHeader != null) {
                    List<ApTransDetails> details = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatus(companyId, apTransHeader.getId(), Constants.ENTITY_ACTIVE);
                    for (var paymentDetails : details) {
                        amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());

                    }
                }
            }

            if (Objects.equals(invoice.getSrcApp(), Constants.MODULE_ID.AR.v())) {
                ArTransHeader arTransHeader = arTransHeaderRepo.findByCompanyIdAndId(companyId, invoice.getTransHeaderId()).orElse(null);
                if (arTransHeader != null) {
                    List<ArTransDetails> details = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatus(companyId, arTransHeader.getId(), Constants.ENTITY_ACTIVE);
                    for (var paymentDetails : details) {
                        amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());

                    }
                }
            }
            Long amount = amountTotalPayment.longValue();
            return GetBillResponse.builder()
                    .result_code(ConstantsAccounting.ErrorCode.SUCCESS.getCode())
                    .result_desc(ConstantsAccounting.ErrorCode.SUCCESS.getMessage())
                    .service_profile(service)
                    .customer_id(customerId)
                    .customer_name(customerName)
                    .customer_addr(customerAddr)
                    .type(type)
                    .bill_id(invoice.getInvoiceNumber())
                    .amount(amount)
                    .remark(customerId + " - Mô tả hóa đơn - " + invoice.getInvoiceNumber())
                    .build();

        } catch (Exception e) {
            return GetBillResponse.builder()
                    .result_code(ConstantsAccounting.ErrorCode.INTERNAL_ERROR.getCode())
                    .result_desc(ConstantsAccounting.ErrorCode.INTERNAL_ERROR.getMessage())
                    .build();
        }
    }

    public PayBillResponse payBill(PayBillRequest request) {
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

            Optional<Invoice> invoiceOpt = invoiceRepository.findByInvoiceNumber(request.getBill_id());
            if (invoiceOpt.isEmpty()) {
                return PayBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.BILL_NOT_FOUND.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.BILL_NOT_FOUND.getMessage())
                        .build();
            }
            Invoice invoice = invoiceOpt.get();
            var amountTotalPayment = BigDecimal.ZERO;
            if (Objects.equals(invoice.getSrcApp(), Constants.MODULE_ID.AP.v())) {
                ApTransHeader apTransHeader = apTransHeaderRepo.findByCompanyIdAndId(companyId, invoice.getTransHeaderId()).orElse(null);
                if (apTransHeader != null) {
                    List<ApTransDetails> details = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatus(companyId, apTransHeader.getId(), Constants.ENTITY_ACTIVE);
                    for (var paymentDetails : details) {
                        amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());

                    }
                }
            }

            if (Objects.equals(invoice.getSrcApp(), Constants.MODULE_ID.AR.v())) {
                ArTransHeader arTransHeader = arTransHeaderRepo.findByCompanyIdAndId(companyId, invoice.getTransHeaderId()).orElse(null);
                if (arTransHeader != null) {
                    List<ArTransDetails> details = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatus(companyId, arTransHeader.getId(), Constants.ENTITY_ACTIVE);
                    for (var paymentDetails : details) {
                        amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());

                    }
                }
            }
            Long billAmount = amountTotalPayment.longValue();
            // Kiểm tra số tiền (nếu có trường paidAmount hoặc amount)
            Long reqAmount = request.getAmount();
            if (!billAmount.equals(reqAmount)) {
                return PayBillResponse.builder()
                        .result_code(ConstantsAccounting.ErrorCode.AMOUNT_NOT_MATCH.getCode())
                        .result_desc(ConstantsAccounting.ErrorCode.AMOUNT_NOT_MATCH.getMessage())
                        .build();
            }

            invoiceRepository.save(invoice);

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