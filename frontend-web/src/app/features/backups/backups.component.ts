import { Component, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import {
  ReactiveFormsModule,
  FormBuilder,
  FormGroup,
  Validators,
} from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { BackupService } from '../../core/services/backup.service';
import { BackupDetails } from '../../core/models/backup.models';


@Component({
  selector: 'app-tenant-list',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './backups.component.html',
})
export class BackupsComponent implements OnInit {

  // ─────────────────────────────────────────────────────
  // Dependencias
  // ─────────────────────────────────────────────────────
  private readonly backupService = inject(BackupService);
  private readonly fb = inject(FormBuilder);

  // ─────────────────────────────────────────────────────
  // Estado reactivo — listado principal (Angular Signals)
  // ─────────────────────────────────────────────────────
  readonly backups      = signal<BackupDetails[]>([]);
  readonly isLoading    = signal<boolean>(true);
  readonly isModalOpen  = signal<boolean>(false);
  readonly isSubmitting = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  readonly showConfirmModal = signal<boolean>(false);
  readonly confirmActionType = signal<'restore' | 'delete' | null>(null);
  readonly selectedBackupName = signal<string | null>(null);
  readonly modalTitle = signal<string>('');
  readonly modalDescription = signal<string>('')
  // ─────────────────────────────────────────────────────
  // Ciclo de vida
  // ─────────────────────────────────────────────────────
  ngOnInit(): void {
    this.cargarDatos();
  }

  // ─────────────────────────────────────────────────────
  // Métodos públicos — listado principal
  // ─────────────────────────────────────────────────────

  /** Carga en paralelo la lista de tenants y planes SaaS */
  cargarDatos(): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);
    this.successMessage.set(null);

    this.backupService
      .getBackups()
      .pipe(finalize(() => this.isLoading.set(false)))
      .subscribe({
        next: (data) => this.backups.set(data),
        error: () => this.errorMessage.set('No se pudieron cargar los backups'),
      });
  }

  crearBackup(): void {
    this.errorMessage.set(null);
    this.successMessage.set(null);

    this.backupService
      .createBackup()
      .subscribe({
        next: (data) => {
          this.successMessage.set(data);
          this.cargarDatos();
        },
        error: () => this.errorMessage.set('No se pudo crear un nuevo backup'),
      });
  }

  openConfirmDialog(type: 'restore' | 'delete', backupName: string): void {
    this.confirmActionType.set(type);
    this.selectedBackupName.set(backupName);

    if (type === 'restore') {
      this.modalTitle.set('¿Restaurar base de datos?');
      this.modalDescription.set(`Estás a punto de restaurar "${backupName}". Esto sobrescribirá todos los datos actuales.`);
    } else {
      this.modalTitle.set('¿Eliminar respaldo?');
      this.modalDescription.set(`Estás a punto de eliminar permanentemente el archivo: "${backupName}"`);
    }

    this.showConfirmModal.set(true);
  }

  onConfirmAction(): void {
    const type = this.confirmActionType();
    const name = this.selectedBackupName();
    if (!name || !type) return;

    this.closeConfirmDialog();
    this.errorMessage.set(null);
    this.successMessage.set(null);

    if (type === 'restore') {
      this.backupService.restoreBackup(name).subscribe({
        next: (data) => this.successMessage.set(data),
        error: () => this.errorMessage.set('No se pudo restaurar el backup'),
      });
    } else {
      this.backupService.deleteBackup(name).subscribe({
        next: (data) => {
          this.successMessage.set(data);
          this.cargarDatos();
        },
        error: () => this.errorMessage.set('No se pudo eliminar el backup'),
      });
    }
  }

  closeConfirmDialog(): void {
    this.showConfirmModal.set(false);
    this.confirmActionType.set(null);
    this.selectedBackupName.set(null);
  }
}
