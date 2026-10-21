package com.xdp.erp.accounting.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Tham số bộ lọc Báo cáo giao dịch tiền và ngân hàng")
public class CashBankReportFilterReq {

    @Schema(description = "Từ ngày (hỗ trợ String định dạng yyyy-MM-dd, yyyy/MM/dd, dd/MM/yyyy hoặc ISO Instant)")
    private String fromDate;

    @Schema(description = "Đến ngày (hỗ trợ String định dạng yyyy-MM-dd, yyyy/MM/dd, dd/MM/yyyy hoặc ISO Instant)")
    private String toDate;

    private Instant fromDateInstant;
    private Instant toDateInstant;

    @Schema(description = "Id Sổ kế toán")
    private Long sobId;

    @Schema(description = "Từ khóa tìm kiếm (số chứng từ, diễn giải, TK, đối tượng...)")
    private String search;

    @Schema(description = "Trạng thái chứng từ: ALL (Tất cả), DRAFT (Nháp - 1), WAITING (Chờ duyệt - 2), APPROVED (Đã duyệt - 3), REJECT (Từ chối - 4), CANCELLED (Đã hủy - 5). Hỗ trợ cả số hoặc chuỗi.")
    private String documentStatus;

    @Schema(description = "Danh sách mã trạng thái lọc (1: Draft, 2: Waiting, 3: Approved, 4: Reject, 5: Cancelled)")
    private List<Integer> documentStatuses;

    @Schema(description = "Loại tài khoản: ALL (Tất cả), CASH (Tiền mặt - nhóm TK 111), BANK (Tiền gửi ngân hàng - nhóm TK 112)")
    private String accountType;

    @Schema(description = "Cấp độ tài khoản (Level COA, ví dụ: 1, 2, 3...)")
    private Integer level;

    @Schema(description = "ID tài khoản tiền (COA)")
    private Long accountId;

    @Schema(description = "Danh sách ID tài khoản tiền (COA)")
    private List<Long> accountIds;

    @Schema(description = "ID Quỹ tiền mặt / Tài khoản ngân hàng (HouseBank)")
    private Long houseBankId;

    @Schema(description = "Danh sách ID Quỹ tiền mặt / Tài khoản ngân hàng (HouseBank)")
    private List<Long> houseBankIds;

    @Schema(description = "ID loại dòng tiền (CashflowType)")
    private Long cashflowTypeId;

    @Schema(description = "Danh sách ID loại dòng tiền (CashflowType)")
    private List<Long> cashflowTypeIds;

    @Schema(description = "ID loại tiền tệ")
    private Long currencyId;

    @Schema(description = "Danh sách ID loại tiền tệ")
    private List<Long> currencyIds;

    @Schema(description = "Loại thu/chi (1: Thu, 2: Chi)")
    private Integer treasuryType;

    @Schema(description = "ID loại giao dịch")
    private Long transactionTypeId;

    @Schema(description = "Danh sách ID loại giao dịch")
    private List<Long> transactionTypeIds;

    @Schema(description = "Số dư đầu kỳ tùy chọn (nếu có)")
    private BigDecimal openingBalance;

    public void normalize() {
        accountIds = appendIfAbsent(accountIds, accountId);
        houseBankIds = appendIfAbsent(houseBankIds, houseBankId);
        cashflowTypeIds = appendIfAbsent(cashflowTypeIds, cashflowTypeId);
        currencyIds = appendIfAbsent(currencyIds, currencyId);
        transactionTypeIds = appendIfAbsent(transactionTypeIds, transactionTypeId);

        if (fromDateInstant != null && toDateInstant != null && fromDateInstant.isAfter(toDateInstant)) {
            Instant temp = fromDateInstant;
            fromDateInstant = toDateInstant;
            toDateInstant = temp;
        }
        if (fromDate != null && toDate != null) {
            String f = fromDate.trim();
            String t = toDate.trim();
            if (f.length() == 10 && t.length() == 10 && f.charAt(4) == '-' && t.charAt(4) == '-' && f.compareTo(t) > 0) {
                fromDate = t;
                toDate = f;
            }
        }
    }

    private static <T> List<T> appendIfAbsent(List<T> list, T item) {
        if (item == null) return list;
        if (list == null || list.isEmpty()) return new ArrayList<>(List.of(item));
        if (!list.contains(item)) {
            List<T> merged = new ArrayList<>(list);
            merged.add(item);
            return merged;
        }
        return list;
    }
}
