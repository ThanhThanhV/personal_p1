package com.xdp.bidv.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.bidv.model.BidvBalanceTransaction;
import com.xdp.bidv.repo.BidvBalanceTransactionRepo;
import com.xdp.bidv.request.BankTransactionImportRow;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@Service
@RequiredArgsConstructor
@Slf4j
public class BankTransactionImportService {

    public static final String SOURCE_API = "API";
    public static final String SOURCE_IMPORT = "IMPORT";
    // Dòng import đã được BIDV đẩy về khớp và bổ sung seq, thông tin ngân hàng
    public static final String SOURCE_IMPORT_CONFIRMED = "IMPORT_CONFIRMED";
    private static final int MAX_ROWS = 5000;

    private static final DateTimeFormatter INPUT_DATE = DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter[] INPUT_TIMES = {
            DateTimeFormatter.ofPattern("H:m:s"),
            DateTimeFormatter.ofPattern("H:m"),
            DateTimeFormatter.ofPattern("HHmmss"),
    };
    // Lưu cùng định dạng BIDV gửi để pool đọc chung một kiểu
    private static final DateTimeFormatter BIDV_DATE = DateTimeFormatter.ofPattern("ddMMyy");
    private static final DateTimeFormatter BIDV_TIME = DateTimeFormatter.ofPattern("HHmmss");

    private final BidvBalanceTransactionRepo transactionRepo;
    private final ObjectMapper objectMapper;

    /**
     * Kiểm tra và đánh dấu từng dòng, không lưu gì.
     */
    public List<BankTransactionImportRow> validate(Long companyId, List<BankTransactionImportRow> rows) {
        if (rows == null || rows.isEmpty()) {
            throw new BusinessException("File không có dòng dữ liệu nào");
        }
        if (rows.size() > MAX_ROWS) {
            throw new BusinessException("Mỗi lần chỉ import tối đa " + MAX_ROWS + " dòng");
        }
        Set<String> keysInFile = new HashSet<>();
        for (BankTransactionImportRow row : rows) {
            normalize(row);
            row.getErrors().clear();
            row.setDuplicate(false);
            validateRow(row);
            if (!row.getErrors().isEmpty()) {
                continue;
            }
            BigDecimal amount = parseAmount(row.getAmount());
            String transDate = parseDate(row.getTransDate()).format(BIDV_DATE);
            boolean existed;
            String key;
            if (row.getSeq() != null) {
                existed = transactionRepo.existsByCompanyIdAndAccountNoAndRefNoAndSeq(
                        companyId, row.getAccountNo(), row.getRefNo(), row.getSeq());
                key = String.join("|", row.getAccountNo(), row.getRefNo(), "seq", row.getSeq());
            } else {
                // Cùng refNo có thể là nhiều giao dịch (tiền chuyển + phí) nên so thêm loại, số tiền, ngày
                existed = transactionRepo.existsByCompanyIdAndAccountNoAndRefNoAndDorcAndAmountAndTransDate(
                        companyId, row.getAccountNo(), row.getRefNo(), row.getDorc(), amount, transDate);
                key = String.join("|", row.getAccountNo(), row.getRefNo(), row.getDorc(),
                        amount.stripTrailingZeros().toPlainString(), transDate);
            }
            boolean repeatedInFile = !keysInFile.add(key);
            row.setDuplicate(existed || repeatedInFile);
        }
        return rows;
    }

    /**
     * Lưu các dòng hợp lệ chưa trùng. Còn dòng lỗi thì không lưu dòng nào.
     *
     * @return số dòng đã lưu và số dòng trùng bị bỏ qua
     */
    @Transactional
    public Map<String, Object> importRows(Long companyId, String uid, List<BankTransactionImportRow> rows) {
        List<BankTransactionImportRow> checked = validate(companyId, rows);
        long invalid = checked.stream().filter(x -> !x.getErrors().isEmpty()).count();
        if (invalid > 0) {
            throw new BusinessException("Còn " + invalid + " dòng lỗi, vui lòng sửa file trước khi import");
        }
        int saved = 0;
        for (BankTransactionImportRow row : checked) {
            if (row.isDuplicate()) {
                continue;
            }
            transactionRepo.save(toEntity(companyId, uid, row));
            saved++;
        }
        log.info("Import bank transaction cid={}, uid={}, saved={}, skipped={}", companyId, uid, saved, checked.size() - saved);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("imported", saved);
        result.put("skippedDuplicate", checked.size() - saved);
        return result;
    }

    private void normalize(BankTransactionImportRow row) {
        row.setAccountNo(trimToNull(row.getAccountNo()));
        row.setTransDate(trimToNull(row.getTransDate()));
        row.setTransTime(trimToNull(row.getTransTime()));
        row.setDorc(row.getDorc() == null ? null : trimToNull(row.getDorc().toUpperCase()));
        row.setAmount(trimToNull(row.getAmount()));
        row.setCurrency(row.getCurrency() == null ? "VND" : trimToNull(row.getCurrency().toUpperCase()));
        if (row.getCurrency() == null) {
            row.setCurrency("VND");
        }
        row.setRefNo(trimToNull(row.getRefNo()));
        row.setSeq(trimToNull(row.getSeq()));
        row.setRemark(trimToNull(row.getRemark()));
        row.setFrBankName(trimToNull(row.getFrBankName()));
        row.setFrAccNo(trimToNull(row.getFrAccNo()));
        row.setFrAccName(trimToNull(row.getFrAccName()));
        row.setToBankName(trimToNull(row.getToBankName()));
        row.setToAccNo(trimToNull(row.getToAccNo()));
        row.setToAccName(trimToNull(row.getToAccName()));
    }

    private void validateRow(BankTransactionImportRow row) {
        List<String> errors = row.getErrors();
        if (row.getAccountNo() == null) {
            errors.add("Thiếu số tài khoản");
        }
        if (row.getRefNo() == null) {
            errors.add("Thiếu số tham chiếu");
        }
        if (!"D".equals(row.getDorc()) && !"C".equals(row.getDorc())) {
            errors.add("Loại phải là D (báo nợ) hoặc C (báo có)");
        }
        if (row.getTransDate() == null) {
            errors.add("Thiếu ngày giao dịch");
        } else if (parseDate(row.getTransDate()) == null) {
            errors.add("Ngày giao dịch phải theo dạng dd/MM/yyyy");
        }
        if (row.getTransTime() != null && parseTime(row.getTransTime()) == null) {
            errors.add("Giờ giao dịch phải theo dạng HH:mm:ss");
        }
        if (row.getAmount() == null) {
            errors.add("Thiếu số tiền");
        } else {
            BigDecimal amount = parseAmount(row.getAmount());
            if (amount == null) {
                errors.add("Số tiền không hợp lệ (chỉ nhập số, dùng dấu chấm cho phần thập phân)");
            } else if (amount.signum() <= 0) {
                errors.add("Số tiền phải lớn hơn 0");
            }
        }
    }

    private BidvBalanceTransaction toEntity(Long companyId, String uid, BankTransactionImportRow row) {
        BidvBalanceTransaction entity = new BidvBalanceTransaction();
        entity.setCompanyId(companyId);
        entity.setCreateBy(uid);
        entity.setUpdateBy(uid);
        entity.setAccountNo(row.getAccountNo());
        entity.setTransDate(parseDate(row.getTransDate()).format(BIDV_DATE));
        LocalTime time = row.getTransTime() == null ? LocalTime.MIDNIGHT : parseTime(row.getTransTime());
        entity.setTransTime(time.format(BIDV_TIME));
        entity.setDorc(row.getDorc());
        entity.setAmount(parseAmount(row.getAmount()));
        entity.setCurrency(row.getCurrency());
        entity.setRefNo(row.getRefNo());
        entity.setSeq(row.getSeq());
        entity.setRemark(row.getRemark());
        entity.setFrBankName(row.getFrBankName());
        entity.setFrAccNo(row.getFrAccNo());
        entity.setFrAccName(row.getFrAccName());
        entity.setToBankName(row.getToBankName());
        entity.setToAccNo(row.getToAccNo());
        entity.setToAccName(row.getToAccName());
        entity.setRawData(toJson(row));
        entity.setStatusTrans("NEW");
        entity.setDuplicated(false);
        entity.setSource(SOURCE_IMPORT);
        return entity;
    }

    private LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value, INPUT_DATE);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private LocalTime parseTime(String value) {
        for (DateTimeFormatter formatter : INPUT_TIMES) {
            try {
                return LocalTime.parse(value, formatter);
            } catch (DateTimeParseException ignored) {
                // thử định dạng tiếp theo
            }
        }
        return null;
    }

    private BigDecimal parseAmount(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String toJson(BankTransactionImportRow row) {
        try {
            Map<String, Object> raw = objectMapper.convertValue(row, Map.class);
            raw.remove("errors");
            raw.remove("duplicate");
            raw.put("source", SOURCE_IMPORT);
            return objectMapper.writeValueAsString(raw);
        } catch (Exception e) {
            return "{}";
        }
    }
}
