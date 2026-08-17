package com.codewithme.datapipelinebe.ingestion.mapper;

import com.codewithme.datapipelinebe.ingestion.raw.CustomerRawRecord;
import com.codewithme.datapipelinebe.ingestion.raw.SourceMetadata;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CustomerRawMapper {

    public CustomerRawRecord map(
            List<Object> row,
            SourceMetadata source
    ) {

        return new CustomerRawRecord(
                source,
                getValue(row, 0),
                getValue(row, 1),
                getValue(row, 2),
                getValue(row, 3),
                getValue(row, 4),
                getValue(row, 5),
                getValue(row, 6)
        );
    }

    private String getValue(
            List<Object> row,
            int index
    ) {

        if (index >= row.size()) {
            return null;
        }

        Object value = row.get(index);

        return value == null
                ? null
                : value.toString();
    }
}