package com.invoiceview;

import com.invoiceview.dto.ExtractedInvoice;
import org.junit.jupiter.api.Test;
import org.springframework.ai.converter.BeanOutputConverter;

import static org.assertj.core.api.Assertions.assertThat;

class ExtractedInvoiceSchemaTest {

    @Test
    void exposesTheExtractionContractAsAnObjectSchema() {
        String schema = new BeanOutputConverter<>(ExtractedInvoice.class).getJsonSchema();
        assertThat(schema)
                .contains("vendorName", "invoiceNumber", "lineItems", "discountRate", "discountAmount")
                .contains("\"type\" : \"object\"");
    }
}
