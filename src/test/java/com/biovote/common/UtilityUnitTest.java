package com.biovote.common;

import com.biovote.common.util.CsvExportUtil;
import com.biovote.common.util.TokenHashUtil;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UtilityUnitTest {

    @Test
    void tokenHashAndReceiptGeneration() {
        String token1 = TokenHashUtil.generateSecureToken();
        String token2 = TokenHashUtil.generateSecureToken();
        assertThat(token1).isNotEqualTo(token2);
        assertThat(TokenHashUtil.sha256Hex(token1)).hasSize(64);
        assertThat(TokenHashUtil.sha256Hex(token1)).isEqualTo(TokenHashUtil.sha256Hex(token1));

        String receipt = TokenHashUtil.generateReceiptCode();
        assertThat(receipt).startsWith("BV-");
        assertThat(receipt.length()).isGreaterThanOrEqualTo(17);
    }

    @Test
    void csvExportSanitizesFormulaInjection() {
        assertThat(CsvExportUtil.escapeCsv("=CMD()")).isEqualTo("'=CMD()");
        assertThat(CsvExportUtil.escapeCsv("+1+1")).isEqualTo("'+1+1");
        assertThat(CsvExportUtil.escapeCsv("Normal, Name")).isEqualTo("\"Normal, Name\"");
    }
}
