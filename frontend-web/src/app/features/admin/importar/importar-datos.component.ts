import { Component, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ImportacionService } from '../../../core/services/importacion.service';
import {
  ValidacionImportacionResponse,
  ResultadoImportacionResponse,
  HistorialImportacion,
} from '../../../core/models/importacion.models';

@Component({
  selector: 'app-importar-datos',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './importar-datos.component.html',
})
export class ImportarDatosComponent implements OnInit {
  private readonly importacionService = inject(ImportacionService);
  private readonly router = inject(Router);

  // ── Estado reactivo ──────────────────────────────────────────────────────────
  readonly selectedFile = signal<File | null>(null);
  readonly isDragging = signal<boolean>(false);
  readonly isValidating = signal<boolean>(false);
  readonly isImporting = signal<boolean>(false);
  readonly isDownloading = signal<boolean>(false);

  readonly validacion = signal<ValidacionImportacionResponse | null>(null);
  readonly resultado = signal<ResultadoImportacionResponse | null>(null);
  readonly historial = signal<HistorialImportacion[]>([]);

  // Modo: "AGREGAR" o "REEMPLAZAR"
  readonly modo = signal<'AGREGAR' | 'REEMPLAZAR'>('AGREGAR');

  // Modal de confirmación para reemplazo
  readonly showModalConfirmarReemplazo = signal<boolean>(false);

  // Mensajes de alerta rápidos
  readonly errorMessage = signal<string | null>(null);

  ngOnInit(): void {
    this.cargarHistorial();
  }

  cargarHistorial(): void {
    this.importacionService.getHistorial().subscribe({
      next: (data) => this.historial.set(data),
      error: (err) => console.error('Error al cargar historial de auditoría:', err),
    });
  }

  // ── Drag & Drop y Selección de Archivo ───────────────────────────────────────

  onDragOver(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging.set(true);
  }

  onDragLeave(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging.set(false);
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging.set(false);

    if (event.dataTransfer?.files && event.dataTransfer.files.length > 0) {
      this.procesarArchivoSeleccionado(event.dataTransfer.files[0]);
    }
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      this.procesarArchivoSeleccionado(input.files[0]);
    }
  }

  procesarArchivoSeleccionado(file: File): void {
    this.errorMessage.set(null);
    this.resultado.set(null);
    this.validacion.set(null);

    if (!file.name.toLowerCase().endsWith('.csv')) {
      this.errorMessage.set('El archivo seleccionado debe tener extensión .csv.');
      return;
    }

    // 20 MB = 20 * 1024 * 1024 bytes
    if (file.size > 20 * 1024 * 1024) {
      this.errorMessage.set('El archivo supera el límite máximo permitido de 20 MB.');
      return;
    }

    this.selectedFile.set(file);
  }

  limpiarArchivo(): void {
    this.selectedFile.set(null);
    this.validacion.set(null);
    this.resultado.set(null);
    this.errorMessage.set(null);
  }

  // ── Acciones de Importación ──────────────────────────────────────────────────

  descargarPlantilla(): void {
    this.isDownloading.set(true);
    this.importacionService.descargarPlantilla().subscribe({
      next: (blob) => {
        this.isDownloading.set(false);
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'plantilla-importacion.csv';
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
      },
      error: (err) => {
        this.isDownloading.set(false);
        this.errorMessage.set('Error al descargar la plantilla CSV.');
        console.error(err);
      },
    });
  }

  validarArchivo(): void {
    const file = this.selectedFile();
    if (!file) return;

    this.isValidating.set(true);
    this.errorMessage.set(null);
    this.resultado.set(null);

    this.importacionService.validarCsv(file).subscribe({
      next: (resp) => {
        this.isValidating.set(false);
        this.validacion.set(resp);
      },
      error: (err) => {
        this.isValidating.set(false);
        const msg = err.error?.message || err.error?.error || 'Error al validar el archivo CSV.';
        this.errorMessage.set(msg);
      },
    });
  }

  iniciarImportacion(): void {
    if (this.modo() === 'REEMPLAZAR') {
      this.showModalConfirmarReemplazo.set(true);
    } else {
      this.ejecutarImportacionConfirmada();
    }
  }

  confirmarReemplazo(): void {
    this.showModalConfirmarReemplazo.set(false);
    this.ejecutarImportacionConfirmada();
  }

  cancelarReemplazo(): void {
    this.showModalConfirmarReemplazo.set(false);
  }

  private ejecutarImportacionConfirmada(): void {
    const file = this.selectedFile();
    if (!file) return;

    this.isImporting.set(true);
    this.errorMessage.set(null);

    this.importacionService.ejecutarImportacion(file, this.modo()).subscribe({
      next: (res) => {
        this.isImporting.set(false);
        this.resultado.set(res);
        this.cargarHistorial();
      },
      error: (err) => {
        this.isImporting.set(false);
        const msg = err.error?.message || err.error?.error || 'Fallo durante la importación transaccional.';
        this.errorMessage.set(msg);
      },
    });
  }

  irAProductos(): void {
    this.router.navigate(['/admin/catalogo']);
  }

  irADashboard(): void {
    this.router.navigate(['/admin/dashboard']);
  }

  irAReportes(): void {
    this.router.navigate(['/admin/reportes']);
  }

  irAPedidos(): void {
    this.router.navigate(['/admin/pedidos']);
  }

  formatearBytes(bytes: number): string {
    if (bytes === 0) return '0 Bytes';
    const k = 1024;
    const sizes = ['Bytes', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
  }
}

