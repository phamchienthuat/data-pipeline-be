package com.codewithme.datapipelinebe.config;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.drive.Drive;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;

@Configuration
public class GoogleDriveConfig {

    @Value("${google.credentials-path}")
    private String credentialsPath;

    @Bean
    public Drive googleDrive() throws IOException, GeneralSecurityException {

        GoogleCredentials credentials =
                ServiceAccountCredentials
                        .fromStream(new FileInputStream(credentialsPath))
                        .createScoped(
                                Collections.singleton(
                                        "https://www.googleapis.com/auth/drive.readonly"
                                )
                        );

        HttpCredentialsAdapter requestInitializer =
                new HttpCredentialsAdapter(credentials);

        return new Drive.Builder(
                GoogleNetHttpTransport.newTrustedTransport(),
                GsonFactory.getDefaultInstance(),
                requestInitializer
        )
                .setApplicationName("data-platform")
                .build();
    }
}
