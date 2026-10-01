package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * Huỷ hàng loạt chứng từ AP/AR. Mỗi id sinh 1 chứng từ huỷ nháp (cancelStatus = 1) với cùng postingDate/docDate
 * của chứng từ gốc.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CancelMultiTransHeaderRequest {

    // Xử lý đồng bộ trong 1 request nên giới hạn số chứng từ mỗi lần gửi để không quá timeout
    public static final int MAX_IDS = 200;

    // id các chứng từ gốc cần huỷ
    private List<Long> ids;

    // 2: ghi đảo, 3: ghi âm
    private Integer postingType;

    // Kiểm tra request, trả về danh sách id đã bỏ trùng/null
    public List<Long> validateAndGetIds() {
        List<Long> validIds = ids == null ? new ArrayList<>() : new ArrayList<>(new LinkedHashSet<>(ids));
        validIds.removeIf(Objects::isNull);
        if (validIds.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.cancel_multi_ids_is_empty);
        }
        if (validIds.size() > MAX_IDS) {
            throw new BusinessException(Constants.ValidationCode.cancel_multi_too_many_ids);
        }
        if (!Objects.equals(postingType, Constants.TRANSACTION_POSTING_TYPE.invert.v())
                && !Objects.equals(postingType, Constants.TRANSACTION_POSTING_TYPE.negative.v())) {
            throw new BusinessException(Constants.ValidationCode.cancel_posting_type_invalid);
        }
        return validIds;
    }
}
