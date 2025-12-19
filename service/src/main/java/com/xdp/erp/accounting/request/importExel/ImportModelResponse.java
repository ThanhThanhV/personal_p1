package com.xdp.erp.accounting.request.importExel;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportModelResponse<T> {
    private List<T> listInvalid;
    private List<T> listValid;
    private List<T> listDuplicate;
    private List<T> listOverwritten;
    private List<T> listSplit;
    private Integer countDuplicate;
    private String duplicationDataMess;
    private List<T> saveList;
}
