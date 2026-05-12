package com.xdp.erp.accounting;

import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.MappedSuperclass;

@MappedSuperclass
public abstract class XDPBasePersistModel<ID> extends PersistableEntity<ID> {
    protected XDPBasePersistModel(XDPBasePersistModel.XDPBasePersistModelBuilder<ID, ?, ?> b) {
        super(b);
    }

    public String toString() {
        return "XDPBasePersistModel()";
    }

    public XDPBasePersistModel() {
    }

    public boolean equals(Object o) {
        if (o == this) {
            return true;
        } else if (!(o instanceof XDPBasePersistModel)) {
            return false;
        } else {
            XDPBasePersistModel<?> other = (XDPBasePersistModel)o;
            return other.canEqual(this);
        }
    }

    protected boolean canEqual(Object other) {
        return other instanceof XDPBasePersistModel;
    }

    public int hashCode() {
        return 1;
    }

    public abstract static class XDPBasePersistModelBuilder<ID, C extends XDPBasePersistModel<ID>, B extends XDPBasePersistModel.XDPBasePersistModelBuilder<ID, C, B>> extends PersistableEntity.PersistableEntityBuilder<ID, C, B> {
        public XDPBasePersistModelBuilder() {
        }

        protected abstract B self();

        public abstract C build();

        public String toString() {
            return "XDPBasePersistModel.XDPBasePersistModelBuilder(super=" + super.toString() + ")";
        }
    }
}