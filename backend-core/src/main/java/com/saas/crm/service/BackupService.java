package com.saas.crm.service;

import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.saas.crm.dto.backup.BackupDetails;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class BackupService {

    @Value("${azure.storage.connection-string}")
    private String connectionString;

    @Value("${azure.storage.container-name}")
    private String containerName;

    @Value("${db.name}")
    private String dbName;
    
    @Value("${db.host}")
    private String dbHost;

    @Value("${spring.datasource.username}")
    private String dbUser;

    @Value("${spring.datasource.password}")
    private String dbPassword;

    @Value("${backup.local.dir}")
    private String localBackupDir;


    public String createBackup() throws Exception {
        Files.createDirectories(Paths.get(localBackupDir));
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        String fileName = "backup_" + timestamp + ".dump";
        Path localFilePath = Paths.get(localBackupDir, fileName);

        ProcessBuilder pb = new ProcessBuilder(
            "pg_dump",
            "-U", dbUser,
            "-h", dbHost,
            "-d", dbName,
            "-F", "c",
            "-f", localFilePath.toString()
        );
        pb.environment().put("PGPASSWORD", dbPassword);
        
        Process process = pb.start();
        int exitCode = process.waitFor();
        
        if (exitCode != 0) {
            throw new RuntimeException("Error: PostgreSQL backup. Codigo: " + exitCode);
        }

        BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();
        
        BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
        if (!containerClient.exists()) {
            containerClient.create();
        }

        BlobClient blobClient = containerClient.getBlobClient(fileName);
        try (FileInputStream fis = new FileInputStream(localFilePath.toFile())) {
            blobClient.upload(fis, localFilePath.toFile().length(), true);
        }

        Files.deleteIfExists(localFilePath);

        return fileName;
    }


    public List<BackupDetails> listBackups() {
        BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();
        
        BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
        List<BackupDetails> backups = new ArrayList<>();

        if (containerClient.exists()) {
            containerClient.listBlobs().forEach(blobItem -> {
                String name = blobItem.getName();
                var props = blobItem.getProperties();
                long size = props.getContentLength() != null ? props.getContentLength() : 0L;
                OffsetDateTime lastModified = props.getLastModified();
                String contentType = props.getContentType();

                backups.add(new BackupDetails(name, size, lastModified, contentType));
            });
        }
        return backups;
    }


    public boolean deleteBackup(String fileName) {
        BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();
        
        BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
        BlobClient blobClient = containerClient.getBlobClient(fileName);

        if (blobClient.exists()) {
            blobClient.delete();
            return true;
        }
        return false;
    }

    
    public String restoreBackup(String fileName) throws Exception {
        Files.createDirectories(Paths.get(localBackupDir));
        Path localFilePath = Paths.get(localBackupDir, fileName);

        // 1. Download file from Azure Blob Storage
        BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();
        
        BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
        BlobClient blobClient = containerClient.getBlobClient(fileName);

        if (!blobClient.exists()) {
            throw new RuntimeException("Backup file not found in Azure Storage: " + fileName);
        }

        try (FileOutputStream fos = new FileOutputStream(localFilePath.toFile())) {
            blobClient.downloadStream(fos);
        }

        ProcessBuilder pb = new ProcessBuilder(
            "pg_restore",
            "-U", dbUser,
            "-h", dbHost,
            "-d", dbName,
            "-c", localFilePath.toString()
        );
        pb.environment().put("PGPASSWORD", dbPassword);

        Process process = pb.start();
        int exitCode = process.waitFor();

        Files.deleteIfExists(localFilePath);

        if (exitCode != 0) {
            throw new RuntimeException("PostgreSQL restore failed with exit code: " + exitCode);
        }

        return "Database successfully restored from backup: " + fileName;
    }
}
