import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators, AbstractControl, ValidationErrors } from '@angular/forms';
import { UsuarioPerfilService } from '../../../core/services/usuario-perfil.service';
import { UsuarioPerfil, UsuarioPerfilUpdate, CambiarPassword } from '../../../core/models/perfil-config.models';

/**
 * Validador personalizado para asegurar que la confirmación coincida con la nueva contraseña
 */
function passwordsMatchValidator(control: AbstractControl): ValidationErrors | null {
  const nueva = control.get('passwordNueva')?.value;
  const confirmacion = control.get('passwordConfirmacion')?.value;
  if (!nueva || !confirmacion) {
    return null;
  }
  return nueva === confirmacion ? null : { passwordsMismatch: true };
}

@Component({
  selector: 'app-perfil-usuario',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './perfil-usuario.component.html'
})
export class PerfilUsuarioComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly usuarioPerfilService = inject(UsuarioPerfilService);

  // ─── Estado reactivo ───────────────────────────────────────
  readonly isLoading = signal<boolean>(false);
  readonly isSavingPerfil = signal<boolean>(false);
  readonly isSavingPassword = signal<boolean>(false);

  readonly perfil = signal<UsuarioPerfil | null>(null);

  // Alertas perfil
  readonly perfilSuccessMsg = signal<string | null>(null);
  readonly perfilErrorMsg = signal<string | null>(null);

  // Alertas contraseña
  readonly passwordSuccessMsg = signal<string | null>(null);
  readonly passwordErrorMsg = signal<string | null>(null);

  // Visibilidad de contraseñas
  readonly showPasswordActual = signal<boolean>(false);
  readonly showPasswordNueva = signal<boolean>(false);
  readonly showPasswordConfirmacion = signal<boolean>(false);

  togglePasswordActual(): void {
    this.showPasswordActual.update(v => !v);
  }

  togglePasswordNueva(): void {
    this.showPasswordNueva.update(v => !v);
  }

  togglePasswordConfirmacion(): void {
    this.showPasswordConfirmacion.update(v => !v);
  }

  // Foto de perfil reactiva
  readonly previewAvatar = signal<string | null>(null);
  readonly fileErrorMsg = signal<string | null>(null);

  // ─── Formularios reactivos ─────────────────────────────────
  perfilForm: FormGroup = this.fb.group({
    email: [{ value: '', disabled: true }],
    nombreCompleto: ['', [Validators.required, Validators.maxLength(120)]],
    cargo: ['', [Validators.maxLength(100)]],
    telefono: ['', [Validators.maxLength(30)]],
    avatarUrl: [''],
  });

  passwordForm: FormGroup = this.fb.group(
    {
      passwordActual: ['', [Validators.required]],
      passwordNueva: ['', [Validators.required, Validators.minLength(6)]],
      passwordConfirmacion: ['', [Validators.required]],
    },
    { validators: passwordsMatchValidator }
  );

  ngOnInit(): void {
    this.cargarPerfil();
  }

  cargarPerfil(): void {
    this.isLoading.set(true);
    this.perfilErrorMsg.set(null);

    this.usuarioPerfilService.getPerfil().subscribe({
      next: (data) => {
        this.perfil.set(data);
        this.previewAvatar.set(data.avatarUrl || null);
        this.perfilForm.patchValue({
          email: data.email,
          nombreCompleto: data.nombreCompleto || '',
          cargo: data.cargo || '',
          telefono: data.telefono || '',
          avatarUrl: data.avatarUrl || '',
        });
        this.isLoading.set(false);
      },
      error: (err) => {
        console.error('Error al cargar perfil:', err);
        this.perfilErrorMsg.set(
          err.error?.mensaje || 'No se pudo cargar la información del perfil.'
        );
        this.isLoading.set(false);
      }
    });
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (!input.files || input.files.length === 0) {
      return;
    }
    const file = input.files[0];
    this.fileErrorMsg.set(null);

    if (!file.type.startsWith('image/')) {
      this.fileErrorMsg.set('El archivo seleccionado debe ser una imagen (PNG, JPG, WEBP, etc.).');
      input.value = '';
      return;
    }

    const MAX_SIZE_MB = 3;
    if (file.size > MAX_SIZE_MB * 1024 * 1024) {
      this.fileErrorMsg.set(`La imagen supera el tamaño máximo permitido de ${MAX_SIZE_MB}MB.`);
      input.value = '';
      return;
    }

    const reader = new FileReader();
    reader.onload = () => {
      const base64String = reader.result as string;
      this.previewAvatar.set(base64String);
      this.perfilForm.patchValue({ avatarUrl: base64String });
      this.perfilForm.markAsDirty();
    };
    reader.onerror = (error) => {
      console.error('Error al leer el archivo de imagen:', error);
      this.fileErrorMsg.set('Ocurrió un error al procesar el archivo seleccionado.');
    };
    reader.readAsDataURL(file);
  }

  removerFoto(): void {
    this.previewAvatar.set(null);
    this.perfilForm.patchValue({ avatarUrl: '' });
    this.perfilForm.markAsDirty();
  }

  onSubmitPerfil(): void {
    if (this.perfilForm.invalid) {
      this.perfilForm.markAllAsTouched();
      return;
    }

    this.isSavingPerfil.set(true);
    this.perfilSuccessMsg.set(null);
    this.perfilErrorMsg.set(null);

    const values = this.perfilForm.getRawValue();
    const updateData: UsuarioPerfilUpdate = {
      nombreCompleto: values.nombreCompleto.trim(),
      cargo: values.cargo ? values.cargo.trim() : null,
      telefono: values.telefono ? values.telefono.trim() : null,
      avatarUrl: values.avatarUrl ? values.avatarUrl.trim() : null,
    };

    this.usuarioPerfilService.updatePerfil(updateData).subscribe({
      next: (updated) => {
        this.perfil.set(updated);
        this.previewAvatar.set(updated.avatarUrl || null);
        this.isSavingPerfil.set(false);
        this.perfilSuccessMsg.set('Datos de perfil actualizados exitosamente.');
        this.perfilForm.markAsPristine();

        setTimeout(() => this.perfilSuccessMsg.set(null), 4000);
      },
      error: (err) => {
        console.error('Error al actualizar perfil:', err);
        this.perfilErrorMsg.set(
          err.error?.mensaje || 'Ocurrió un error al actualizar los datos del perfil.'
        );
        this.isSavingPerfil.set(false);
      }
    });
  }

  onSubmitPassword(): void {
    if (this.passwordForm.invalid) {
      this.passwordForm.markAllAsTouched();
      return;
    }

    this.isSavingPassword.set(true);
    this.passwordSuccessMsg.set(null);
    this.passwordErrorMsg.set(null);

    const values = this.passwordForm.value;
    const req: CambiarPassword = {
      passwordActual: values.passwordActual,
      passwordNueva: values.passwordNueva,
    };

    this.usuarioPerfilService.cambiarPassword(req).subscribe({
      next: (res) => {
        this.isSavingPassword.set(false);
        this.passwordSuccessMsg.set(res.mensaje || 'Contraseña actualizada exitosamente.');
        this.passwordForm.reset();

        setTimeout(() => this.passwordSuccessMsg.set(null), 4000);
      },
      error: (err) => {
        console.error('Error al cambiar contraseña:', err);
        this.passwordErrorMsg.set(
          err.error?.mensaje || 'Error al cambiar contraseña. Verifique que su contraseña actual sea correcta.'
        );
        this.isSavingPassword.set(false);
      }
    });
  }

  getIniciales(): string {
    const nombre = this.perfil()?.nombreCompleto || this.perfil()?.email || 'U';
    const partes = nombre.trim().split(' ');
    if (partes.length >= 2) {
      return (partes[0][0] + partes[1][0]).toUpperCase();
    }
    return nombre.substring(0, 2).toUpperCase();
  }
}
