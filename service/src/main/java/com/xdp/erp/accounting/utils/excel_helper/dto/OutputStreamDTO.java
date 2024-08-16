package com.xdp.erp.accounting.utils.excel_helper.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.io.ByteArrayOutputStream;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class OutputStreamDTO {

    String fileName;

    ByteArrayOutputStream byteArrayOutputStream;

}
