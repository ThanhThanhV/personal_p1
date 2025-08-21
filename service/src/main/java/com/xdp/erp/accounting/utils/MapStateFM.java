package com.xdp.erp.accounting.utils;

import com.xdp.erp.md.share.utils.Constants;

public class MapStateFM {
    //    state FM value 5 => Mới
//    state FM value 2 => Chờ duyệt
//    state FM value 1 => Phê duyệt
//    state FM value 3 => Từ chối
//    state FM value 4 => Hủy bỏ
//    state FM value 6 => Mở lại
//    state FM value -9 =>
    public static Integer mapPRState(int stage) {
        if (stage == Constants.TRANSACTION_HEADER_STATUS.approved.v()) {
            return 1;
        } else if (stage == Constants.TRANSACTION_HEADER_STATUS.waiting.v()) {
            return 2;

        } else if (stage == Constants.TRANSACTION_HEADER_STATUS.reject.v()) {
            return 2;
        }
        return null;
    }

}