package com.xdp.bidv.test;

import com.xdp.bidv.request.BidvH2hProperties;
import lombok.RequiredArgsConstructor;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openpgp.*;
import org.bouncycastle.openpgp.operator.jcajce.JcaKeyFingerprintCalculator;
import org.bouncycastle.openpgp.operator.jcajce.JcePGPDataEncryptorBuilder;
import org.bouncycastle.openpgp.operator.jcajce.JcePublicKeyKeyEncryptionMethodGenerator;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.Security;
import java.util.Base64;
import java.util.Date;
import java.util.Iterator;

@Service
@RequiredArgsConstructor
public class BidvPgpEncryptTestService {

    private final BidvH2hProperties properties;

    static {
        Security.addProvider(new BouncyCastleProvider());
    }

    public String encryptLikeBidv(String plainJson) {
        try {
            PGPPublicKey publicKey;

            try (InputStream publicKeyInput =
                         new FileInputStream(properties.getPublicKeyPath())) {
                publicKey = readEncryptionPublicKey(publicKeyInput);
            }

            byte[] encryptedBytes =
                    encrypt(plainJson.getBytes(StandardCharsets.UTF_8), publicKey);

            return Base64.getEncoder().encodeToString(encryptedBytes);

        } catch (Exception e) {
            throw new RuntimeException("Encrypt BIDV test data failed: " + e.getMessage(), e);
        }
    }

    private PGPPublicKey readEncryptionPublicKey(InputStream inputStream) throws Exception {
        PGPPublicKeyRingCollection keyRingCollection =
                new PGPPublicKeyRingCollection(
                        PGPUtil.getDecoderStream(inputStream),
                        new JcaKeyFingerprintCalculator()
                );

        Iterator<PGPPublicKeyRing> keyRingIterator =
                keyRingCollection.getKeyRings();

        while (keyRingIterator.hasNext()) {
            PGPPublicKeyRing keyRing = keyRingIterator.next();

            Iterator<PGPPublicKey> keyIterator = keyRing.getPublicKeys();

            while (keyIterator.hasNext()) {
                PGPPublicKey key = keyIterator.next();

                if (key.isEncryptionKey()) {
                    return key;
                }
            }
        }

        throw new IllegalArgumentException("Không tìm thấy Public Key dùng để encrypt");
    }

    private byte[] encrypt(byte[] data, PGPPublicKey publicKey) throws Exception {
        ByteArrayOutputStream encryptedOutput = new ByteArrayOutputStream();

        PGPEncryptedDataGenerator encryptedDataGenerator =
                new PGPEncryptedDataGenerator(
                        new JcePGPDataEncryptorBuilder(PGPEncryptedData.AES_256)
                                .setWithIntegrityPacket(true)
                                .setSecureRandom(new SecureRandom())
                                .setProvider("BC")
                );

        encryptedDataGenerator.addMethod(
                new JcePublicKeyKeyEncryptionMethodGenerator(publicKey)
                        .setProvider("BC")
        );

        try (OutputStream encryptedStream =
                     encryptedDataGenerator.open(encryptedOutput, new byte[4096])) {

            PGPCompressedDataGenerator compressedDataGenerator =
                    new PGPCompressedDataGenerator(PGPCompressedData.ZIP);

            try (OutputStream compressedStream =
                         compressedDataGenerator.open(encryptedStream)) {

                PGPLiteralDataGenerator literalDataGenerator =
                        new PGPLiteralDataGenerator();

                try (OutputStream literalStream =
                             literalDataGenerator.open(
                                     compressedStream,
                                     PGPLiteralData.BINARY,
                                     "bidv-data.json",
                                     data.length,
                                     new Date()
                             )) {
                    literalStream.write(data);
                }
            }
        }

        return encryptedOutput.toByteArray();
    }
}