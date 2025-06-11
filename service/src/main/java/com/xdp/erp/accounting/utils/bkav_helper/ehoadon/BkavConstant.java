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

    public static enum PAYMENT_METHOD {
        cash(1),
        transfer(2),
        cash_transfer(3),
        export_to_branch(4),
        gift(5),
        clearing_debt(6),
        returns(7),
        sale_no_money(8),
        export_to_use(9),
        no_receive(10),

        ;

        Integer value;

        private PAYMENT_METHOD(Integer v) {
            this.value = v;
        }

        public Integer v() {
            return this.value;
        }
    }

    public static enum INVOICE_TYPE {
        vat(1),
        sell(2),
        sell_to_organization(3),

        ;

        Integer value;

        private INVOICE_TYPE(Integer v) {
            this.value = v;
        }

        public Integer v() {
            return this.value;
        }
    }

    public static enum ITEM_TYPE {
        goods_service((byte) 0),
        other_tax((byte) 1),
        other_fee((byte) 2),
        serve_fee((byte) 3),
        note((byte) 4),
        surcharge((byte) 5),
        ;

        byte value;

        private ITEM_TYPE(byte v) {
            this.value = v;
        }

        public byte v() {
            return this.value;
        }
    }

    public static enum TAX_RATE {
        rate_0(0D),
        rate_5(5D),
        rate_10(10D),
        rate_3_5(3.5D),
        rate_7(7D),
        rate_8(8D),
        no_rate(-1D),
        ;

        Double value;

        private TAX_RATE(Double v) {
            this.value = v;
        }

        public Double v() {
            return this.value;
        }
    }

    public static enum TAX_RATE_ID {
        rate_0(1),
        rate_5(2),
        rate_10(3),
        rate_3_5(7),
        rate_7(8),
        rate_8(9),
        no_rate(4),
        ;

        int value;

        private TAX_RATE_ID(int v) {
            this.value = v;
        }

        public int v() {
            return this.value;
        }
    }

    public static enum RECEIVE_TYPE {
        email(1),
        sms(2),
        email_and_sms(3),
        fast_delivery(4),
        ;

        int value;

        private RECEIVE_TYPE(int v) {
            this.value = v;
        }

        public int v() {
            return this.value;
        }
    }
}
