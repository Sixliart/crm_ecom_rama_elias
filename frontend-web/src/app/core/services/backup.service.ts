import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { BackupDetails} from '../models/backup.models';
import { API_BASE_V1 } from '../util';

const API_BASE = `${API_BASE_V1}/backups`;
/**
 * Servicio para consumo de los endpoints de Backup
 *
 * Los headers `Authorization: Bearer <token>` y `X-Tenant-Id` se inyectan
 * automáticamente por el `jwtInterceptor` configurado en `app.config.ts`.
 * No se necesita ningún header adicional en este servicio.
 */
@Injectable({ providedIn: 'root' })
export class BackupService {
  private readonly http = inject(HttpClient);

  getBackups(): Observable<BackupDetails[]> {
    return this.http.get<BackupDetails[]>(API_BASE);
  }

  createBackup(): Observable<string> {
    return this.http.post(API_BASE, {}, {responseType: 'text'});
  }

  deleteBackup(backupName: string): Observable<string> {
    return this.http.delete(`${API_BASE}/${backupName}`, {responseType: 'text'});
  }

  restoreBackup(backupName: string): Observable<string> {
    return this.http.post(`${API_BASE}/restore/${backupName}`, {}, {responseType: 'text'});
  }
}
