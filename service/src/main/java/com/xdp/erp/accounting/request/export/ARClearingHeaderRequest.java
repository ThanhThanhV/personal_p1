package com.xdp.erp.accounting.request.export;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.Set;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ARClearingHeaderRequest extends ClearingHeaderRequest {

    // Ma khach hang
    Set<Long> customerIds;

}
