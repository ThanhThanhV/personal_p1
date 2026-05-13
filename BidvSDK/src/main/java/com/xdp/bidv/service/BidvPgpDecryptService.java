package com.xdp.bidv.service;

import com.xdp.bidv.request.BidvH2hProperties;
import lombok.RequiredArgsConstructor;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openpgp.*;
import org.bouncycastle.openpgp.operator.jcajce.JcaKeyFingerprintCalculator;
import org.bouncycastle.openpgp.operator.jcajce.JcePublicKeyDataDecryptorFactoryBuilder;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.Security;
import java.util.Base64;
import java.util.Iterator;

@Service
@RequiredArgsConstructor
public class BidvPgpDecryptService {

    private final BidvH2hProperties properties;

    static {
        Security.addProvider(new BouncyCastleProvider());
    }

    public String decryptBidvData(String base64EncryptedData) {
        try {
            byte[] encryptedBytes = Base64.getDecoder().decode(base64EncryptedData);

            try (
                    InputStream encryptedInput =
                            new ByteArrayInputStream(encryptedBytes);

                    InputStream privateKeyInput =
                            new FileInputStream(properties.getPrivateKeyPath())
            ) {
                return decryptPgp(encryptedInput, privateKeyInput);
            }

        } catch (Exception e) {
            throw new RuntimeException("Giải mã data BIDV thất bại: " + e.getMessage(), e);
        }
    }

    private String decryptPgp(
            InputStream encryptedInput,
            InputStream privateKeyInput
    ) throws Exception {

        InputStream pgpInput = PGPUtil.getDecoderStream(encryptedInput);

        PGPObjectFactory pgpFactory = new PGPObjectFactory(
                pgpInput,
                new JcaKeyFingerprintCalculator()
        );

        Object firstObject = pgpFactory.nextObject();

        PGPEncryptedDataList encryptedDataList =
                firstObject instanceof PGPEncryptedDataList
                        ? (PGPEncryptedDataList) firstObject
                        : (PGPEncryptedDataList) pgpFactory.nextObject();

        PGPSecretKeyRingCollection secretKeyRingCollection =
                new PGPSecretKeyRingCollection(
                        PGPUtil.getDecoderStream(privateKeyInput),
                        new JcaKeyFingerprintCalculator()
                );

        PGPPrivateKey privateKey = null;
        PGPPublicKeyEncryptedData encryptedData = null;

        Iterator<PGPEncryptedData> iterator =
                encryptedDataList.getEncryptedDataObjects();

        while (iterator.hasNext()) {
            Object item = iterator.next();

            if (!(item instanceof PGPPublicKeyEncryptedData current)) {
                continue;
            }

            PGPSecretKey secretKey =
                    secretKeyRingCollection.getSecretKey(current.getKeyID());

            if (secretKey == null) {
                continue;
            }

            /**
             * Private key KHÔNG có passphrase.
             */
            privateKey = secretKey.extractPrivateKey(null);

            encryptedData = current;
            break;
        }

        if (privateKey == null || encryptedData == null) {
            throw new IllegalArgumentException("Không tìm thấy Private Key phù hợp");
        }

        InputStream clearDataInput = encryptedData.getDataStream(
                new JcePublicKeyDataDecryptorFactoryBuilder()
                        .setProvider("BC")
                        .build(privateKey)
        );

        PGPObjectFactory plainFactory = new PGPObjectFactory(
                clearDataInput,
                new JcaKeyFingerprintCalculator()
        );

        Object message = plainFactory.nextObject();

        if (message instanceof PGPCompressedData compressedData) {
            PGPObjectFactory compressedFactory =
                    new PGPObjectFactory(
                            compressedData.getDataStream(),
                            new JcaKeyFingerprintCalculator()
                    );

            message = compressedFactory.nextObject();
        }

        if (message instanceof PGPLiteralData literalData) {
            try (InputStream input = literalData.getInputStream()) {
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
        }

        throw new IllegalArgumentException("PGP message không hợp lệ");
    }
}