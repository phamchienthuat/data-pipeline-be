package com.codewithme.datapipelinebe.source;

import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.model.ValueRange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

@Component
@RequiredArgsConstructor
public class GoogleSheetsSource {

    private final Sheets sheets;

    public List<List<Object>> read(
            String spreadsheetId,
            String range
    ) throws IOException {

        ValueRange response =
                sheets.spreadsheets()
                        .values()
                        .get(spreadsheetId, range)
                        .execute();

        return response.getValues() == null
                ? Collections.emptyList()
                : response.getValues();
    }
}