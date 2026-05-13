package com.xdp.bidv.service;

import com.xdp.bidv.request.BidvH2hProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class BidvAuthService {

    private final BidvH2hProperties properties;

    public boolean isValid(String authorization) {
        if (authorization == null || !authorization.startsWith("Basic ")) {
            return false;
        }

        String base64 = authorization.substring("Basic ".length());
        String decoded = new String(
                Base64.getDecoder().decode(base64),
                StandardCharsets.UTF_8
        );

        String expected = properties.getUsername() + ":" + properties.getPassword();

        return expected.equals(decoded);
    }

    public String mask(String authorization) {
        if (authorization == null || authorization.length() < 12) {
            return "EMPTY";
        }

        return authorization.substring(0, 10) + "******";
    }
}
