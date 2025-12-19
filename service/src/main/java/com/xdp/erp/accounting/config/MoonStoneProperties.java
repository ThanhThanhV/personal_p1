package com.xdp.erp.accounting.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@Data
@ConfigurationProperties(prefix = "nspace.service.moonstone")
public class MoonStoneProperties {
    /**
     * Company ID for MoonStone
     * Example: 139
     */
    private Long cid;

    /**
     * Company UID for MoonStone
     * Example: system
     */
    private String uid;

    // Default constructor
    public MoonStoneProperties() {
    }

    /**
     * Check if CID is configured
     * @return true if CID is not null
     */
    public boolean hasCid() {
        return cid != null;
    }

    /**
     * Check if CID is configured
     * @return true if CID is not null
     */
    public boolean hasUid() {
        return uid != null;
    }

    /**
     * Get CID as String
     * @return String representation of CID or null
     */
    public String getCidAsString() {
        return cid != null ? cid.toString() : null;
    }

    /**
     * Get UID as String
     * @return String representation of UID or null
     */
    public String getUidAsString() {
        return uid != null ? uid : null;
    }

    @Override
    public String toString() {
        return "MoonStoneProperties{" +
                ", cid=" + cid +
                ", uid=" + uid +
                '}';
    }

}
