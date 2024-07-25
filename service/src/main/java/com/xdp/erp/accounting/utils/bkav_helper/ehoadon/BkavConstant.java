package com.xdp.erp.accounting.utils.bkav_helper.ehoadon;

public final class BkavConstant
{
    public static final int RESULT_LIST = 1;
    public static final int RESULT_OBJECT = 2;

    public static enum INVOICE_STATUS {
        init(1),
        publish(2),
        cancel(3),
        delete(4),
        waitingReplace(5),
        replace(6),
        waitingAdjust(7),
        adjust(8),
        replaced(9),
        adjusted(10),
        empty(11),
        notUse(12),
        waitingCancel(13),
        waitingDiscount(14),
        discount(15)
        ;

        Integer value;

        private INVOICE_STATUS(Integer v) {
            this.value = v;
        }

        public Integer v() {
            return this.value;
        }
    }
}
