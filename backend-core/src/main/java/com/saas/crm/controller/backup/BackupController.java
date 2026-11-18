package com.saas.crm.controller.backup;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.saas.crm.dto.backup.BackupDetails;
import com.saas.crm.service.BackupService;

import lombok.RequiredArgsConstructor;

import java.util.List;

@RestController
@RequestMapping("/api/v1/backups")
@RequiredArgsConstructor
public class BackupController {

    private final BackupService backupService;

    @PostMapping
    public ResponseEntity<String> createBackup() {
        try {
            String fileName = backupService.createBackup();
            return ResponseEntity.ok("Backup created and uploaded successfully: " + fileName);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Backup failed: " + e.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<List<BackupDetails>> listBackups() {
        List<BackupDetails> backups = backupService.listBackups();
        return ResponseEntity.ok(backups);
    }

    @DeleteMapping("/{fileName}")
    public ResponseEntity<String> deleteBackup(@PathVariable String fileName) {
        boolean deleted = backupService.deleteBackup(fileName);
        if (deleted) {
            return ResponseEntity.ok("Backup deleted successfully: " + fileName);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/restore/{fileName}")
    public ResponseEntity<String> restoreBackup(@PathVariable String fileName) {
        try {
            String result = backupService.restoreBackup(fileName);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Restore failed: " + e.getMessage());
        }
    }
}