package com.biovote.config;

import com.biovote.biometric.entity.BiometricProviderType;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "biovote")
public class BioVoteProperties {

    private Biometric biometric = new Biometric();
    private WebAuthn webauthn = new WebAuthn();
    private Voting voting = new Voting();
    private RateLimit rateLimit = new RateLimit();
    private Seed seed = new Seed();
    private Storage storage = new Storage();

    public Biometric getBiometric() {
        return biometric;
    }

    public void setBiometric(Biometric biometric) {
        this.biometric = biometric;
    }

    public WebAuthn getWebauthn() {
        return webauthn;
    }

    public void setWebauthn(WebAuthn webauthn) {
        this.webauthn = webauthn;
    }

    public Voting getVoting() {
        return voting;
    }

    public void setVoting(Voting voting) {
        this.voting = voting;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public void setRateLimit(RateLimit rateLimit) {
        this.rateLimit = rateLimit;
    }

    public Seed getSeed() {
        return seed;
    }

    public void setSeed(Seed seed) {
        this.seed = seed;
    }

    public Storage getStorage() {
        return storage;
    }

    public void setStorage(Storage storage) {
        this.storage = storage;
    }

    public static class Biometric {
        private BiometricProviderType provider = BiometricProviderType.WEBAUTHN_PASSKEY;
        private String usbAgentUrl = "http://localhost:8765";

        public BiometricProviderType getProvider() {
            return provider;
        }

        public void setProvider(BiometricProviderType provider) {
            this.provider = provider;
        }

        public String getUsbAgentUrl() {
            return usbAgentUrl;
        }

        public void setUsbAgentUrl(String usbAgentUrl) {
            this.usbAgentUrl = usbAgentUrl;
        }
    }

    public static class WebAuthn {
        private String rpId = "localhost";
        private String rpName = "BioVote";
        private List<String> allowedOrigins = List.of("http://localhost:8080", "https://localhost:8080");
        private int challengeTtlSeconds = 120;
        private boolean requireUserVerification = true;

        public String getRpId() {
            return rpId;
        }

        public void setRpId(String rpId) {
            this.rpId = rpId;
        }

        public String getRpName() {
            return rpName;
        }

        public void setRpName(String rpName) {
            this.rpName = rpName;
        }

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }

        public int getChallengeTtlSeconds() {
            return challengeTtlSeconds;
        }

        public void setChallengeTtlSeconds(int challengeTtlSeconds) {
            this.challengeTtlSeconds = challengeTtlSeconds;
        }

        public boolean isRequireUserVerification() {
            return requireUserVerification;
        }

        public void setRequireUserVerification(boolean requireUserVerification) {
            this.requireUserVerification = requireUserVerification;
        }
    }

    public static class Voting {
        private int authorizationTtlSeconds = 300;

        public int getAuthorizationTtlSeconds() {
            return authorizationTtlSeconds;
        }

        public void setAuthorizationTtlSeconds(int authorizationTtlSeconds) {
            this.authorizationTtlSeconds = authorizationTtlSeconds;
        }
    }

    public static class RateLimit {
        private int authRequestsPerMinute = 30;
        private int biometricRequestsPerMinute = 30;

        public int getAuthRequestsPerMinute() {
            return authRequestsPerMinute;
        }

        public void setAuthRequestsPerMinute(int authRequestsPerMinute) {
            this.authRequestsPerMinute = authRequestsPerMinute;
        }

        public int getBiometricRequestsPerMinute() {
            return biometricRequestsPerMinute;
        }

        public void setBiometricRequestsPerMinute(int biometricRequestsPerMinute) {
            this.biometricRequestsPerMinute = biometricRequestsPerMinute;
        }
    }

    public static class Seed {
        private boolean enabled = false;
        private String superAdminName = "Platform Super Administrator";
        private String superAdminEmail = "superadmin@biovote.edu";
        private String superAdminPassword;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getSuperAdminName() {
            return superAdminName;
        }

        public void setSuperAdminName(String superAdminName) {
            this.superAdminName = superAdminName;
        }

        public String getSuperAdminEmail() {
            return superAdminEmail;
        }

        public void setSuperAdminEmail(String superAdminEmail) {
            this.superAdminEmail = superAdminEmail;
        }

        public String getSuperAdminPassword() {
            return superAdminPassword;
        }

        public void setSuperAdminPassword(String superAdminPassword) {
            this.superAdminPassword = superAdminPassword;
        }
    }

    public static class Storage {
        private String orgDocumentsDir = "./data/org-documents";
        private long maxDocumentBytes = 5 * 1024 * 1024;

        public String getOrgDocumentsDir() {
            return orgDocumentsDir;
        }

        public void setOrgDocumentsDir(String orgDocumentsDir) {
            this.orgDocumentsDir = orgDocumentsDir;
        }

        public long getMaxDocumentBytes() {
            return maxDocumentBytes;
        }

        public void setMaxDocumentBytes(long maxDocumentBytes) {
            this.maxDocumentBytes = maxDocumentBytes;
        }
    }
}
