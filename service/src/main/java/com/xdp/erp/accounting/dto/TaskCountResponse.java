package com.xdp.erp.accounting.dto;

public interface TaskCountResponse {
    Long getCountAll();

    Long getCountPending();

    Long getCountApproved();

    Long getCountRequest();
}
