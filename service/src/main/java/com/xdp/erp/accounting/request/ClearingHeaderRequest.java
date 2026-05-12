package com.xdp.erp.accounting.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;
import java.util.Set;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ClearingHeaderRequest {

    String search;

    // Ma tai khoan
    Set<Long> accountIds;

    // Ma nha cung cap
    Set<Long> vendorIds;

    // Ma tien te
    Set<Long> currencyIds;

    // Trang thai can tru (-1: Tat ca; 0: Dong; 1: Mo)
    Integer clearingStatus;

    // Tinh trang no (1: No truoc han; 2: No den han; 3: No qua han)
    Integer debitStatus;

    // Hach toan (1: No; 2: Co)
    Integer recordType;

    String exportType; // (pdf || excel)

    Instant fromDate;

    Instant toDate;

}
