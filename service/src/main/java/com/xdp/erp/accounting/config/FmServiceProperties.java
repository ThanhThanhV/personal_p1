package com.xdp.erp.accounting.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for FM Service
 * Maps to nspace.service.fm-service.* properties in application.yml
 */
@Component
@ConfigurationProperties(prefix = "nspace.service.fm-service")
public class FmServiceProperties {

    /**
     * Headers configuration for FM service requests
     * Example: {"key":"test","cid":0,"uid":"system"}
     */
    private String headers;

    /**
     * API key for FM service authentication
     */
    private String key;

    /**
     * FM service endpoint URL
     * Example: http://dev-api.xdp.vn/xdp/fm
     */
    private String URL;

    /**
     * Company ID for FM service
     * Example: 3014215589704704
     */
    private Long cid;

    // Default constructor
    public FmServiceProperties() {
    }

    // Getters and Setters
    public String getHeaders() {
        return headers;
    }

    public void setHeaders(String headers) {
        this.headers = headers;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getURL() {
        return URL;
    }

    public void setURL(String URL) {
        this.URL = URL;
    }

    /**
     * Get the Company ID (CID) for FM service
     * @return Long CID value from configuration
     */
    public Long getCid() {
        return cid;
    }

    public void setCid(Long cid) {
        this.cid = cid;
    }

    // Utility methods

    /**
     * Check if CID is configured
     * @return true if CID is not null
     */
    public boolean hasCid() {
        return cid != null;
    }

    /**
     * Get CID as String
     * @return String representation of CID or null
     */
    public String getCidAsString() {
        return cid != null ? cid.toString() : null;
    }

    /**
     * Check if all required FM service properties are configured
     * @return true if all properties are set
     */
    public boolean isFullyConfigured() {
        return headers != null && key != null && URL != null && cid != null;
    }

    @Override
    public String toString() {
        return "FmServiceProperties{" +
                "headers='" + headers + '\'' +
                ", key='" + key + '\'' +
                ", URL='" + URL + '\'' +
                ", cid=" + cid +
                '}';
    }
}