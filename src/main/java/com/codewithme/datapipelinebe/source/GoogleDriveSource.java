package com.codewithme.datapipelinebe.source;

import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.FileList;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.regex.Pattern;


@Component
@RequiredArgsConstructor
public class GoogleDriveSource {

    private static final String GOOGLE_SHEET_MIME_TYPE = "application/vnd.google-apps.spreadsheet";
    private static final Pattern CUSTOMER_FILE_NAME_PATTERN =
            Pattern.compile("^customers_\\d{4}_\\d{2}_\\d{2}.*$");

    private final Drive drive;

    public List<File> listFiles(String folderId) throws IOException {

        FileList result = drive.files()
                .list()
                .setQ("'" + folderId + "' in parents and trashed = false")
                .setFields("files(id,name,mimeType)")
                .execute();

        return result.getFiles();
    }

    public List<File> listCustomerSheets(String folderId) throws IOException {

        FileList result = drive.files()
                .list()
                .setQ("'" + folderId + "' in parents and trashed = false and mimeType = '" + GOOGLE_SHEET_MIME_TYPE + "'")
                .setFields("files(id,name,mimeType)")
                .execute();

        return result.getFiles().stream()
                .filter(file -> CUSTOMER_FILE_NAME_PATTERN.matcher(file.getName()).matches())
                .toList();
    }
}