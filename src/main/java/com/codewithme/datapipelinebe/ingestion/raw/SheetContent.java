package com.codewithme.datapipelinebe.ingestion.raw;

import java.util.List;

public record SheetContent(

        List<Object> header,
        List<List<Object>> dataRows

) {
}
