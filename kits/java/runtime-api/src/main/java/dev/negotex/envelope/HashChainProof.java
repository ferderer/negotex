package dev.negotex.envelope;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Exact hash inputs. For genesis these are the marker, initial payload digest, time and process version;
 * otherwise they are the predecessor hash, execution result, time and handler version.
 * The result can contain business data; do not log or persist it by default.
 */
public record HashChainProof(String previousHash, String result, Instant timestamp, String version) {

    public static HashChainProof genesis(String payloadHash, Instant timestamp, String processVersion) {
        return new HashChainProof("GENESIS", payloadHash, timestamp, processVersion);
    }

    public String hash() {
        return sha256(previousHash + "§" + result + "§" + timestamp + "§" + version);
    }

    static String sha256(String input) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    @Override
    public String toString() {
        return "HashChainProof[timestamp=" + timestamp + "]";
    }
}
