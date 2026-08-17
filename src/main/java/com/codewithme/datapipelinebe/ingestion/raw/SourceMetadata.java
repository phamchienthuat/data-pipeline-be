package com.codewithme.datapipelinebe.ingestion.raw;

public record SourceMetadata(

        String fileId,
        String fileName,
        String sheetName,
        int rowNumber

) {
}