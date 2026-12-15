-- Default non-secret platform settings
INSERT INTO system_settings (setting_key, setting_value, description)
VALUES
    ('biometric.active_provider', 'SIMULATED', 'Active biometric provider configured by Super Admin (SIMULATED or USB_FINGERPRINT)'),
    ('platform.name', 'BioVote', 'Display name of the platform'),
    ('platform.prototype_notice', 'Academic & product prototype using simulated biometrics. Not certified for public or government elections.', 'Displayed governance disclaimer'),
    ('voting.authorization_ttl_seconds', '300', 'Lifetime of a single-use anonymous voting authorization token in seconds')
ON CONFLICT (setting_key) DO NOTHING;
