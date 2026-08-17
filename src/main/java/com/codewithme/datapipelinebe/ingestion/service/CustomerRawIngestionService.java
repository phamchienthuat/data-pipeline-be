package com.codewithme.datapipelinebe.ingestion.service;

import com.codewithme.datapipelinebe.ingestion.mapper.CustomerRawMapper;
import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;
import com.codewithme.datapipelinebe.ingestion.raw.SheetContent;
import com.codewithme.datapipelinebe.ingestion.raw.SourceMetadata;
import com.codewithme.datapipelinebe.ingestion.validation.CustomerSchemaValidator;
import com.codewithme.datapipelinebe.source.GoogleSheetsSource;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomerRawIngestionService {

    private final CustomerSchemaValidator schemaValidator;
    private final CustomerRawMapper rawMapper;

    public List<CustomerRawRecord> ingest(
            List<List<Object>> rows,
            String fileId,
            String fileName,
            String sheetName
    ) {

        if (rows.isEmpty()) {
            return Collections.emptyList();
        }

        List<Object> header = rows.getFirst();

        schemaValidator.validate(header);

        List<CustomerRawRecord> result =
                new ArrayList<>();

        for (int i = 1; i < rows.size(); i++) {

            SourceMetadata metadata =
                    new SourceMetadata(
                            fileId,
                            fileName,
                            sheetName,
                            i + 1
                    );

            CustomerRawRecord rawRecord =
                    rawMapper.map(
                            rows.get(i),
                            metadata
                    );

            result.add(rawRecord);
        }

        return result;
    }
}