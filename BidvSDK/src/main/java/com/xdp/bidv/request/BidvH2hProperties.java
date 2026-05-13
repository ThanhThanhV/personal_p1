package com.xdp.bidv.request;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "nspace.bidv.h2h")
public class BidvH2hProperties {
    private String username;
    private String password;
    private Long cid;

    /**
     * private key ERP dùng để giải mã data BIDV
     */
    private String publicKeyPath;

    private String privateKeyPath;
}
