package com.xdp.bidv.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.bidv.model.BidvBalanceTransaction;
import com.xdp.bidv.model.BidvH2hInboundLog;
import com.xdp.bidv.repo.BidvBalanceTransactionRepo;
import com.xdp.bidv.repo.BidvH2hInboundLogRepo;
import com.xdp.bidv.request.BidvBalanceRequest;
import com.xdp.bidv.response.BidvBalanceResponse;
import com.xdp.erp.accounting.share.dto.bank.BidvTransactionDTO;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.apache.commons.lang3.StringUtils.trim;


@Service
@RequiredArgsConstructor
@Slf4j
public class BidvH2hBalanceService {

    private final BidvH2hInboundLogRepo logRepo;
    private final BidvBalanceTransactionRepo transactionRepo;
    private final BidvAuthService authService;
    private final BidvPgpDecryptService decryptService;
    private final ObjectMapper objectMapper;
    @Autowired
    EventPublish eventPublish;

    @Transactional
    public BidvBalanceResponse receive(
            Long companyId,
            String requestId,
            String authorization,
            BidvBalanceRequest request
    ) {
        BidvH2hInboundLog h2hInboundLog = saveRawLog(companyId, requestId, authorization, request);

        try {
            if (!authService.isValid(authorization)) {
                updateLogError(h2hInboundLog, "INVALID_AUTH", "Basic Auth không hợp lệ");
                return BidvBalanceResponse.error("Invalid authorization");
            }

            if (request == null || request.getData() == null || request.getData().isBlank()) {
                throw new IllegalArgumentException("data không được trống");
            }

            String decryptedData = decryptService.decryptBidvData(request.getData());

            h2hInboundLog.setDecryptedData(decryptedData);
            h2hInboundLog.setStatusLog("DECRYPTED");
            logRepo.save(h2hInboundLog);

            List<BidvTransactionDTO> transactions = objectMapper.readValue(
                    decryptedData,
                    new TypeReference<>() {
                    }
            );

            for (BidvTransactionDTO dto : transactions) {
                saveTransaction(companyId, h2hInboundLog.getId(), dto);
            }

            h2hInboundLog.setStatusLog("SUCCESS");
            logRepo.save(h2hInboundLog);
            Map<String, Object> dataSync = new HashMap<>();
            dataSync.put("transactions", transactions); // Ma Kho
            dataSync.put("event", "BIDV");
            eventPublish.publish(
                    "erp-accounting-service-v2-ttt", // scm-inv-service-sync-gl
                    companyId,
                    EventRequest.builder()
                            .companyId(companyId)
                            .event("BANK-SYNC")
                            .payload(dataSync)
                            .build());
            return BidvBalanceResponse.success();

        } catch (Exception e) {
            log.error("Receive BIDV H2H failed", e);
            updateLogError(h2hInboundLog, "FAILED", e.getMessage());
            return BidvBalanceResponse.error(e.getMessage());
        }
    }

    private BidvH2hInboundLog saveRawLog(
            Long companyId,
            String requestId,
            String authorization,
            BidvBalanceRequest request
    ) {
        BidvH2hInboundLog log = new BidvH2hInboundLog();
        log.setCompanyId(companyId);
        log.setRequestId(requestId);
        log.setBankCode(request != null ? request.getBankCode() : null);
        log.setEncryptedData(request != null ? request.getData() : null);
        log.setAuthorizationMasked(authService.mask(authorization));
        log.setStatusLog("RECEIVED");
        return logRepo.save(log);
    }

    private void saveTransaction(
            Long companyId,
            Long logId,
            BidvTransactionDTO dto
    ) {

        if (dto == null) {
            return;
        }

        String accountNo = trim(dto.getAccountNo());
        String refNo = trim(dto.getRefNo());
        String seq = trim(dto.getSeq());

        /**
         * Theo tài liệu BIDV:
         * refNo + seq dùng chống duplicate.
         */
        if (accountNo == null || refNo == null || seq == null) {
            log.warn(
                    "BIDV transaction thiếu accountNo/refNo/seq. accountNo={}, refNo={}, seq={}",
                    accountNo,
                    refNo,
                    seq
            );
            return;
        }

        boolean existed = transactionRepo.existsByCompanyIdAndAccountNoAndRefNoAndSeq(
                companyId,
                accountNo,
                refNo,
                seq
        );

        /**
         * BIDV retry -> duplicate.
         */
        if (existed) {
            log.info(
                    "Duplicate BIDV transaction detected. accountNo={}, refNo={}, seq={}",
                    accountNo,
                    refNo,
                    seq
            );
            return;
        }

        try {

            BidvBalanceTransaction entity = new BidvBalanceTransaction();

            entity.setCompanyId(companyId);
            entity.setLogId(logId);

            entity.setAccountNo(accountNo);

            entity.setAmount(toBigDecimal(dto.getAmount()));

            entity.setCurrency(trim(dto.getCurrency()));

            entity.setTransDate(trim(dto.getTransDate()));

            entity.setTransTime(trim(dto.getTransTime()));

            entity.setDorc(trim(dto.getDorc()));

            entity.setSeq(seq);

            entity.setRefNo(refNo);

            entity.setRemark(trim(dto.getRemark()));

            entity.setFrBankCode(trim(dto.getFrBankCode()));

            entity.setFrAccName(trim(dto.getFrAccName()));

            entity.setFrAccNo(trim(dto.getFrAccNo()));

            entity.setFrBankName(trim(dto.getFrBankName()));

            entity.setToBankCode(trim(dto.getToBankCode()));

            entity.setToAccName(trim(dto.getToAccName()));

            entity.setToAccNo(trim(dto.getToAccNo()));

            entity.setToBankName(trim(dto.getToBankName()));

            entity.setEndBal(toBigDecimal(dto.getEndBal()));

            entity.setChannelRef(trim(dto.getChannelRef()));

            entity.setChannelId(trim(dto.getChannelID()));

            entity.setBusinessDate(trim(dto.getBusinessDate()));

            entity.setVa(trim(dto.getVa()));

            entity.setTransCode(trim(dto.getTransCode()));

            entity.setExt1(trim(dto.getExt1()));

            entity.setExt2(trim(dto.getExt2()));

            entity.setExt3(trim(dto.getExt3()));

            entity.setExt4(trim(dto.getExt4()));

            entity.setExt5(trim(dto.getExt5()));

            entity.setRawData(toJson(dto));

            entity.setStatusTrans("NEW");

            entity.setDuplicated(false);

            transactionRepo.save(entity);

            log.info(
                    "Saved BIDV transaction success. accountNo={}, refNo={}, seq={}",
                    accountNo,
                    refNo,
                    seq
            );
            //them xu ly du lieu sau khi luu vao db o day, khong nen de trong transaction de tranh bi rollback se mat du lieu,
            // neu co exception thi chi co log loi ma khong mat du lieu da luu
//            publishAfterCommit(saved);
        } catch (DataIntegrityViolationException ex) {
            log.warn(
                    "Duplicate BIDV transaction by unique constraint. accountNo={}, refNo={}, seq={}",
                    accountNo,
                    refNo,
                    seq
            );
        } catch (Exception ex) {
            log.error(
                    "Save BIDV transaction failed. accountNo={}, refNo={}, seq={}",
                    accountNo,
                    refNo,
                    seq,
                    ex
            );

            throw ex;
        }
    }

    private String toJson(Object object) {
        try {
            return objectMapper.writeValueAsString(object);
        } catch (Exception e) {
            return "{}";
        }
    }
    private BigDecimal toBigDecimal(String value) {
        if (value == null || value.isBlank()) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(value);
    }

    private void updateLogError(BidvH2hInboundLog log, String status, String error) {
        log.setStatusLog(status);
        log.setErrorMessage(error);
        logRepo.save(log);
    }
}