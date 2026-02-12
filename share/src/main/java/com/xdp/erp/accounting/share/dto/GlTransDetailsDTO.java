package com.xdp.erp.accounting.share.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.GlTransDetailsSegmentDTO;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Setter
@Getter
public class GlTransDetailsDTO extends XDPBaseDTO {
    private Long id;
    private Long glTransHeaderId;
    private Long accountId;
    private Integer recordType;
    private BigDecimal transactionAmount;
    private BigDecimal localAmount;
    private String description;
    private Long referenceItemId;
    private Long segment01 = 0L;
    private Long segment02 = 0L;
    private Long segment03 = 0L;
    private Long segment04 = 0L;
    private Long segment05 = 0L;
    private Long segment06 = 0L;
    private Long segment07 = 0L;
    private Long segment08 = 0L;
    private Long segment09 = 0L;
    private Long segment10 = 0L;
    private Long taxId;
    private Boolean isTax;
    private Long activityCenterId;
    private Long itemId;
    private Long poHeaderId;
    private Long poDetailId;
    private Long doHeaderId;
    private Long doDetailId;
    private Integer srcApp;
    private List<GlTransDetailsSegmentDTO> segments;
    private Long controllingAreaId;
    private String orgCode;

    protected GlTransDetailsDTO(GlTransDetailsDTOBuilder<?, ?> b) {
        super(b);
        this.id = b.id;
        this.glTransHeaderId = b.glTransHeaderId;
        this.accountId = b.accountId;
        this.recordType = b.recordType;
        this.transactionAmount = b.transactionAmount;
        this.localAmount = b.localAmount;
        this.description = b.description;
        this.referenceItemId = b.referenceItemId;
        this.segment01 = b.segment01;
        this.segment02 = b.segment02;
        this.segment03 = b.segment03;
        this.segment04 = b.segment04;
        this.segment05 = b.segment05;
        this.segment06 = b.segment06;
        this.segment07 = b.segment07;
        this.segment08 = b.segment08;
        this.segment09 = b.segment09;
        this.segment10 = b.segment10;
        this.taxId = b.taxId;
        this.isTax = b.isTax;
        this.activityCenterId = b.activityCenterId;
        this.itemId = b.itemId;
        this.poHeaderId = b.poHeaderId;
        this.poDetailId = b.poDetailId;
        this.doHeaderId = b.doHeaderId;
        this.doDetailId = b.doDetailId;
        this.srcApp = b.srcApp;
        this.segments = b.segments;
        this.controllingAreaId = b.controllingAreaId;
        this.orgCode = b.orgCode;
    }

    public static GlTransDetailsDTOBuilder<?, ?> builder() {
        return new GlTransDetailsDTOBuilderImpl();
    }



    public boolean equals(Object o) {
        if (o == this) {
            return true;
        } else if (!(o instanceof GlTransDetailsDTO)) {
            return false;
        } else {
            GlTransDetailsDTO other = (GlTransDetailsDTO)o;
            if (!other.canEqual(this)) {
                return false;
            } else {
                Object this$id = this.getId();
                Object other$id = other.getId();
                if (this$id == null) {
                    if (other$id != null) {
                        return false;
                    }
                } else if (!this$id.equals(other$id)) {
                    return false;
                }

                Object this$glTransHeaderId = this.getGlTransHeaderId();
                Object other$glTransHeaderId = other.getGlTransHeaderId();
                if (this$glTransHeaderId == null) {
                    if (other$glTransHeaderId != null) {
                        return false;
                    }
                } else if (!this$glTransHeaderId.equals(other$glTransHeaderId)) {
                    return false;
                }

                Object this$accountId = this.getAccountId();
                Object other$accountId = other.getAccountId();
                if (this$accountId == null) {
                    if (other$accountId != null) {
                        return false;
                    }
                } else if (!this$accountId.equals(other$accountId)) {
                    return false;
                }

                Object this$recordType = this.getRecordType();
                Object other$recordType = other.getRecordType();
                if (this$recordType == null) {
                    if (other$recordType != null) {
                        return false;
                    }
                } else if (!this$recordType.equals(other$recordType)) {
                    return false;
                }

                Object this$referenceItemId = this.getReferenceItemId();
                Object other$referenceItemId = other.getReferenceItemId();
                if (this$referenceItemId == null) {
                    if (other$referenceItemId != null) {
                        return false;
                    }
                } else if (!this$referenceItemId.equals(other$referenceItemId)) {
                    return false;
                }

                Object this$segment01 = this.getSegment01();
                Object other$segment01 = other.getSegment01();
                if (this$segment01 == null) {
                    if (other$segment01 != null) {
                        return false;
                    }
                } else if (!this$segment01.equals(other$segment01)) {
                    return false;
                }

                Object this$segment02 = this.getSegment02();
                Object other$segment02 = other.getSegment02();
                if (this$segment02 == null) {
                    if (other$segment02 != null) {
                        return false;
                    }
                } else if (!this$segment02.equals(other$segment02)) {
                    return false;
                }

                Object this$segment03 = this.getSegment03();
                Object other$segment03 = other.getSegment03();
                if (this$segment03 == null) {
                    if (other$segment03 != null) {
                        return false;
                    }
                } else if (!this$segment03.equals(other$segment03)) {
                    return false;
                }

                Object this$segment04 = this.getSegment04();
                Object other$segment04 = other.getSegment04();
                if (this$segment04 == null) {
                    if (other$segment04 != null) {
                        return false;
                    }
                } else if (!this$segment04.equals(other$segment04)) {
                    return false;
                }

                Object this$segment05 = this.getSegment05();
                Object other$segment05 = other.getSegment05();
                if (this$segment05 == null) {
                    if (other$segment05 != null) {
                        return false;
                    }
                } else if (!this$segment05.equals(other$segment05)) {
                    return false;
                }

                Object this$segment06 = this.getSegment06();
                Object other$segment06 = other.getSegment06();
                if (this$segment06 == null) {
                    if (other$segment06 != null) {
                        return false;
                    }
                } else if (!this$segment06.equals(other$segment06)) {
                    return false;
                }

                Object this$segment07 = this.getSegment07();
                Object other$segment07 = other.getSegment07();
                if (this$segment07 == null) {
                    if (other$segment07 != null) {
                        return false;
                    }
                } else if (!this$segment07.equals(other$segment07)) {
                    return false;
                }

                Object this$segment08 = this.getSegment08();
                Object other$segment08 = other.getSegment08();
                if (this$segment08 == null) {
                    if (other$segment08 != null) {
                        return false;
                    }
                } else if (!this$segment08.equals(other$segment08)) {
                    return false;
                }

                Object this$segment09 = this.getSegment09();
                Object other$segment09 = other.getSegment09();
                if (this$segment09 == null) {
                    if (other$segment09 != null) {
                        return false;
                    }
                } else if (!this$segment09.equals(other$segment09)) {
                    return false;
                }

                Object this$segment10 = this.getSegment10();
                Object other$segment10 = other.getSegment10();
                if (this$segment10 == null) {
                    if (other$segment10 != null) {
                        return false;
                    }
                } else if (!this$segment10.equals(other$segment10)) {
                    return false;
                }

                Object this$taxId = this.getTaxId();
                Object other$taxId = other.getTaxId();
                if (this$taxId == null) {
                    if (other$taxId != null) {
                        return false;
                    }
                } else if (!this$taxId.equals(other$taxId)) {
                    return false;
                }

                Object this$isTax = this.getIsTax();
                Object other$isTax = other.getIsTax();
                if (this$isTax == null) {
                    if (other$isTax != null) {
                        return false;
                    }
                } else if (!this$isTax.equals(other$isTax)) {
                    return false;
                }

                Object this$activityCenterId = this.getActivityCenterId();
                Object other$activityCenterId = other.getActivityCenterId();
                if (this$activityCenterId == null) {
                    if (other$activityCenterId != null) {
                        return false;
                    }
                } else if (!this$activityCenterId.equals(other$activityCenterId)) {
                    return false;
                }

                Object this$itemId = this.getItemId();
                Object other$itemId = other.getItemId();
                if (this$itemId == null) {
                    if (other$itemId != null) {
                        return false;
                    }
                } else if (!this$itemId.equals(other$itemId)) {
                    return false;
                }

                Object this$poHeaderId = this.getPoHeaderId();
                Object other$poHeaderId = other.getPoHeaderId();
                if (this$poHeaderId == null) {
                    if (other$poHeaderId != null) {
                        return false;
                    }
                } else if (!this$poHeaderId.equals(other$poHeaderId)) {
                    return false;
                }

                Object this$poDetailId = this.getPoDetailId();
                Object other$poDetailId = other.getPoDetailId();
                if (this$poDetailId == null) {
                    if (other$poDetailId != null) {
                        return false;
                    }
                } else if (!this$poDetailId.equals(other$poDetailId)) {
                    return false;
                }

                Object this$doHeaderId = this.getDoHeaderId();
                Object other$doHeaderId = other.getDoHeaderId();
                if (this$doHeaderId == null) {
                    if (other$doHeaderId != null) {
                        return false;
                    }
                } else if (!this$doHeaderId.equals(other$doHeaderId)) {
                    return false;
                }

                Object this$doDetailId = this.getDoDetailId();
                Object other$doDetailId = other.getDoDetailId();
                if (this$doDetailId == null) {
                    if (other$doDetailId != null) {
                        return false;
                    }
                } else if (!this$doDetailId.equals(other$doDetailId)) {
                    return false;
                }

                Object this$srcApp = this.getSrcApp();
                Object other$srcApp = other.getSrcApp();
                if (this$srcApp == null) {
                    if (other$srcApp != null) {
                        return false;
                    }
                } else if (!this$srcApp.equals(other$srcApp)) {
                    return false;
                }

                Object this$controllingAreaId = this.getControllingAreaId();
                Object other$controllingAreaId = other.getControllingAreaId();
                if (this$controllingAreaId == null) {
                    if (other$controllingAreaId != null) {
                        return false;
                    }
                } else if (!this$controllingAreaId.equals(other$controllingAreaId)) {
                    return false;
                }

                Object this$transactionAmount = this.getTransactionAmount();
                Object other$transactionAmount = other.getTransactionAmount();
                if (this$transactionAmount == null) {
                    if (other$transactionAmount != null) {
                        return false;
                    }
                } else if (!this$transactionAmount.equals(other$transactionAmount)) {
                    return false;
                }

                Object this$localAmount = this.getLocalAmount();
                Object other$localAmount = other.getLocalAmount();
                if (this$localAmount == null) {
                    if (other$localAmount != null) {
                        return false;
                    }
                } else if (!this$localAmount.equals(other$localAmount)) {
                    return false;
                }

                Object this$description = this.getDescription();
                Object other$description = other.getDescription();
                if (this$description == null) {
                    if (other$description != null) {
                        return false;
                    }
                } else if (!this$description.equals(other$description)) {
                    return false;
                }

                Object this$segments = this.getSegments();
                Object other$segments = other.getSegments();
                if (this$segments == null) {
                    if (other$segments != null) {
                        return false;
                    }
                } else if (!this$segments.equals(other$segments)) {
                    return false;
                }

                return true;
            }
        }
    }

    protected boolean canEqual(Object other) {
        return other instanceof GlTransDetailsDTO;
    }

    public int hashCode() {
        int PRIME = 59;
        int result = 1;
        Object $id = this.getId();
        result = result * 59 + ($id == null ? 43 : $id.hashCode());
        Object $glTransHeaderId = this.getGlTransHeaderId();
        result = result * 59 + ($glTransHeaderId == null ? 43 : $glTransHeaderId.hashCode());
        Object $accountId = this.getAccountId();
        result = result * 59 + ($accountId == null ? 43 : $accountId.hashCode());
        Object $recordType = this.getRecordType();
        result = result * 59 + ($recordType == null ? 43 : $recordType.hashCode());
        Object $referenceItemId = this.getReferenceItemId();
        result = result * 59 + ($referenceItemId == null ? 43 : $referenceItemId.hashCode());
        Object $segment01 = this.getSegment01();
        result = result * 59 + ($segment01 == null ? 43 : $segment01.hashCode());
        Object $segment02 = this.getSegment02();
        result = result * 59 + ($segment02 == null ? 43 : $segment02.hashCode());
        Object $segment03 = this.getSegment03();
        result = result * 59 + ($segment03 == null ? 43 : $segment03.hashCode());
        Object $segment04 = this.getSegment04();
        result = result * 59 + ($segment04 == null ? 43 : $segment04.hashCode());
        Object $segment05 = this.getSegment05();
        result = result * 59 + ($segment05 == null ? 43 : $segment05.hashCode());
        Object $segment06 = this.getSegment06();
        result = result * 59 + ($segment06 == null ? 43 : $segment06.hashCode());
        Object $segment07 = this.getSegment07();
        result = result * 59 + ($segment07 == null ? 43 : $segment07.hashCode());
        Object $segment08 = this.getSegment08();
        result = result * 59 + ($segment08 == null ? 43 : $segment08.hashCode());
        Object $segment09 = this.getSegment09();
        result = result * 59 + ($segment09 == null ? 43 : $segment09.hashCode());
        Object $segment10 = this.getSegment10();
        result = result * 59 + ($segment10 == null ? 43 : $segment10.hashCode());
        Object $taxId = this.getTaxId();
        result = result * 59 + ($taxId == null ? 43 : $taxId.hashCode());
        Object $isTax = this.getIsTax();
        result = result * 59 + ($isTax == null ? 43 : $isTax.hashCode());
        Object $activityCenterId = this.getActivityCenterId();
        result = result * 59 + ($activityCenterId == null ? 43 : $activityCenterId.hashCode());
        Object $itemId = this.getItemId();
        result = result * 59 + ($itemId == null ? 43 : $itemId.hashCode());
        Object $poHeaderId = this.getPoHeaderId();
        result = result * 59 + ($poHeaderId == null ? 43 : $poHeaderId.hashCode());
        Object $poDetailId = this.getPoDetailId();
        result = result * 59 + ($poDetailId == null ? 43 : $poDetailId.hashCode());
        Object $doHeaderId = this.getDoHeaderId();
        result = result * 59 + ($doHeaderId == null ? 43 : $doHeaderId.hashCode());
        Object $doDetailId = this.getDoDetailId();
        result = result * 59 + ($doDetailId == null ? 43 : $doDetailId.hashCode());
        Object $srcApp = this.getSrcApp();
        result = result * 59 + ($srcApp == null ? 43 : $srcApp.hashCode());
        Object $controllingAreaId = this.getControllingAreaId();
        result = result * 59 + ($controllingAreaId == null ? 43 : $controllingAreaId.hashCode());
        Object $transactionAmount = this.getTransactionAmount();
        result = result * 59 + ($transactionAmount == null ? 43 : $transactionAmount.hashCode());
        Object $localAmount = this.getLocalAmount();
        result = result * 59 + ($localAmount == null ? 43 : $localAmount.hashCode());
        Object $description = this.getDescription();
        result = result * 59 + ($description == null ? 43 : $description.hashCode());
        Object $segments = this.getSegments();
        result = result * 59 + ($segments == null ? 43 : $segments.hashCode());
        return result;
    }

    public String toString() {
        Long var10000 = this.getId();
        return "GlTransDetailsDTO(id=" + var10000 + ", glTransHeaderId=" + this.getGlTransHeaderId() + ", accountId=" + this.getAccountId() + ", recordType=" + this.getRecordType() + ", transactionAmount=" + String.valueOf(this.getTransactionAmount()) + ", localAmount=" + String.valueOf(this.getLocalAmount()) + ", description=" + this.getDescription() + ", referenceItemId=" + this.getReferenceItemId() + ", segment01=" + this.getSegment01() + ", segment02=" + this.getSegment02() + ", segment03=" + this.getSegment03() + ", segment04=" + this.getSegment04() + ", segment05=" + this.getSegment05() + ", segment06=" + this.getSegment06() + ", segment07=" + this.getSegment07() + ", segment08=" + this.getSegment08() + ", segment09=" + this.getSegment09() + ", segment10=" + this.getSegment10() + ", taxId=" + this.getTaxId() + ", isTax=" + this.getIsTax() + ", activityCenterId=" + this.getActivityCenterId() + ", itemId=" + this.getItemId() + ", poHeaderId=" + this.getPoHeaderId() + ", poDetailId=" + this.getPoDetailId() + ", doHeaderId=" + this.getDoHeaderId() + ", doDetailId=" + this.getDoDetailId() + ", srcApp=" + this.getSrcApp() + ", segments=" + String.valueOf(this.getSegments()) + ", controllingAreaId=" + this.getControllingAreaId() + ")";
    }

    public GlTransDetailsDTO(Long id, Long glTransHeaderId, Long accountId, Integer recordType, BigDecimal transactionAmount, BigDecimal localAmount, String description, Long referenceItemId, Long segment01, Long segment02, Long segment03, Long segment04, Long segment05, Long segment06, Long segment07, Long segment08, Long segment09, Long segment10, Long taxId, Boolean isTax, Long activityCenterId, Long itemId, Long poHeaderId, Long poDetailId, Long doHeaderId, Long doDetailId, Integer srcApp, List<GlTransDetailsSegmentDTO> segments, Long controllingAreaId) {
        this.id = id;
        this.glTransHeaderId = glTransHeaderId;
        this.accountId = accountId;
        this.recordType = recordType;
        this.transactionAmount = transactionAmount;
        this.localAmount = localAmount;
        this.description = description;
        this.referenceItemId = referenceItemId;
        this.segment01 = segment01;
        this.segment02 = segment02;
        this.segment03 = segment03;
        this.segment04 = segment04;
        this.segment05 = segment05;
        this.segment06 = segment06;
        this.segment07 = segment07;
        this.segment08 = segment08;
        this.segment09 = segment09;
        this.segment10 = segment10;
        this.taxId = taxId;
        this.isTax = isTax;
        this.activityCenterId = activityCenterId;
        this.itemId = itemId;
        this.poHeaderId = poHeaderId;
        this.poDetailId = poDetailId;
        this.doHeaderId = doHeaderId;
        this.doDetailId = doDetailId;
        this.srcApp = srcApp;
        this.segments = segments;
        this.controllingAreaId = controllingAreaId;
    }

    public GlTransDetailsDTO() {
    }

    public abstract static class GlTransDetailsDTOBuilder<C extends GlTransDetailsDTO, B extends GlTransDetailsDTOBuilder<C, B>> extends XDPBaseDTO.XDPBaseDTOBuilder<C, B> {
        private Long id;
        private Long glTransHeaderId;
        private Long accountId;
        private Integer recordType;
        private BigDecimal transactionAmount;
        private BigDecimal localAmount;
        private String description;
        private Long referenceItemId;
        private Long segment01;
        private Long segment02;
        private Long segment03;
        private Long segment04;
        private Long segment05;
        private Long segment06;
        private Long segment07;
        private Long segment08;
        private Long segment09;
        private Long segment10;
        private Long taxId;
        private Boolean isTax;
        private Long activityCenterId;
        private Long itemId;
        private Long poHeaderId;
        private Long poDetailId;
        private Long doHeaderId;
        private Long doDetailId;
        private Integer srcApp;
        private List<GlTransDetailsSegmentDTO> segments;
        private Long controllingAreaId;
        private String orgCode;

        public B id(Long id) {
            this.id = id;
            return (B)this.self();
        }

        public B glTransHeaderId(Long glTransHeaderId) {
            this.glTransHeaderId = glTransHeaderId;
            return (B)this.self();
        }

        public B accountId(Long accountId) {
            this.accountId = accountId;
            return (B)this.self();
        }

        public B recordType(Integer recordType) {
            this.recordType = recordType;
            return (B)this.self();
        }

        public B transactionAmount(BigDecimal transactionAmount) {
            this.transactionAmount = transactionAmount;
            return (B)this.self();
        }

        public B localAmount(BigDecimal localAmount) {
            this.localAmount = localAmount;
            return (B)this.self();
        }

        public B description(String description) {
            this.description = description;
            return (B)this.self();
        }

        public B referenceItemId(Long referenceItemId) {
            this.referenceItemId = referenceItemId;
            return (B)this.self();
        }

        public B segment01(Long segment01) {
            this.segment01 = segment01;
            return (B)this.self();
        }

        public B segment02(Long segment02) {
            this.segment02 = segment02;
            return (B)this.self();
        }

        public B segment03(Long segment03) {
            this.segment03 = segment03;
            return (B)this.self();
        }

        public B segment04(Long segment04) {
            this.segment04 = segment04;
            return (B)this.self();
        }

        public B segment05(Long segment05) {
            this.segment05 = segment05;
            return (B)this.self();
        }

        public B segment06(Long segment06) {
            this.segment06 = segment06;
            return (B)this.self();
        }

        public B segment07(Long segment07) {
            this.segment07 = segment07;
            return (B)this.self();
        }

        public B segment08(Long segment08) {
            this.segment08 = segment08;
            return (B)this.self();
        }

        public B segment09(Long segment09) {
            this.segment09 = segment09;
            return (B)this.self();
        }

        public B segment10(Long segment10) {
            this.segment10 = segment10;
            return (B)this.self();
        }

        public B taxId(Long taxId) {
            this.taxId = taxId;
            return (B)this.self();
        }

        public B isTax(Boolean isTax) {
            this.isTax = isTax;
            return (B)this.self();
        }

        public B activityCenterId(Long activityCenterId) {
            this.activityCenterId = activityCenterId;
            return (B)this.self();
        }

        public B itemId(Long itemId) {
            this.itemId = itemId;
            return (B)this.self();
        }

        public B poHeaderId(Long poHeaderId) {
            this.poHeaderId = poHeaderId;
            return (B)this.self();
        }

        public B poDetailId(Long poDetailId) {
            this.poDetailId = poDetailId;
            return (B)this.self();
        }

        public B doHeaderId(Long doHeaderId) {
            this.doHeaderId = doHeaderId;
            return (B)this.self();
        }

        public B doDetailId(Long doDetailId) {
            this.doDetailId = doDetailId;
            return (B)this.self();
        }

        public B srcApp(Integer srcApp) {
            this.srcApp = srcApp;
            return (B)this.self();
        }

        public B segments(List<GlTransDetailsSegmentDTO> segments) {
            this.segments = segments;
            return (B)this.self();
        }

        public B controllingAreaId(Long controllingAreaId) {
            this.controllingAreaId = controllingAreaId;
            return (B)this.self();
        }

        public B orgCode(String orgCode) {
            this.orgCode = orgCode;
            return (B)this.self();
        }

        protected abstract B self();

        public abstract C build();

        public String toString() {
            String var10000 = super.toString();
            return "GlTransDetailsDTO.GlTransDetailsDTOBuilder(super=" + var10000 + ", id=" + this.id + ", glTransHeaderId=" + this.glTransHeaderId + ", accountId=" + this.accountId + ", recordType=" + this.recordType + ", transactionAmount=" + String.valueOf(this.transactionAmount) + ", localAmount=" + String.valueOf(this.localAmount) + ", description=" + this.description + ", referenceItemId=" + this.referenceItemId + ", segment01=" + this.segment01 + ", segment02=" + this.segment02 + ", segment03=" + this.segment03 + ", segment04=" + this.segment04 + ", segment05=" + this.segment05 + ", segment06=" + this.segment06 + ", segment07=" + this.segment07 + ", segment08=" + this.segment08 + ", segment09=" + this.segment09 + ", segment10=" + this.segment10 + ", taxId=" + this.taxId + ", isTax=" + this.isTax + ", activityCenterId=" + this.activityCenterId + ", itemId=" + this.itemId + ", poHeaderId=" + this.poHeaderId + ", poDetailId=" + this.poDetailId + ", doHeaderId=" + this.doHeaderId + ", doDetailId=" + this.doDetailId + ", srcApp=" + this.srcApp + ", segments=" + String.valueOf(this.segments) + ", controllingAreaId=" + this.controllingAreaId + ", orgCode=" + this.orgCode + ")";
        }
    }

    private static final class GlTransDetailsDTOBuilderImpl extends GlTransDetailsDTOBuilder<GlTransDetailsDTO, GlTransDetailsDTOBuilderImpl> {
        protected GlTransDetailsDTOBuilderImpl self() {
            return this;
        }

        public GlTransDetailsDTO build() {
            return new GlTransDetailsDTO(this);
        }
    }
}

