import { Component, inject, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../../core/services/auth.service';
import { VerificacionEmailResponse } from '../../../core/models/auth.models';

@Component({
  selector: 'app-verificar-correo',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule],
  templateUrl: './verificar-correo.component.html'
})
export class VerificarCorreoComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly authService = inject(AuthService);

  // Estados: 'cargando' | 'exito' | 'error' | 'solicitar-reenvio'
  readonly estado = signal<'cargando' | 'exito' | 'error' | 'solicitar-reenvio'>('cargando');
  readonly mensaje = signal<string>('Verificando tu cuenta de correo electrónico...');
  readonly datosRespuesta = signal<VerificacionEmailResponse | null>(null);

  // Formulario de reenvío
  emailReenvio = '';
  readonly reenviando = signal<boolean>(false);
  readonly mensajeReenvio = signal<string | null>(null);

  ngOnInit(): void {
    const token = this.route.snapshot.queryParamMap.get('token');

    if (!token) {
      this.estado.set('solicitar-reenvio');
      this.mensaje.set('No se proporcionó ningún token de verificación en el enlace.');
      return;
    }

    this.verificar(token);
  }

  verificar(token: string): void {
    this.estado.set('cargando');
    this.mensaje.set('Validando el token de seguridad con el servidor...');

    this.authService.verificarEmail(token).subscribe({
      next: (res) => {
        this.datosRespuesta.set(res);
        this.mensaje.set(res.mensaje || '¡Tu correo electrónico ha sido verificado con éxito!');
        this.estado.set('exito');
      },
      error: (err: unknown) => {
        let errorMsg = 'No pudimos verificar tu correo. El enlace puede haber expirado o ya fue utilizado.';
        if (err instanceof HttpErrorResponse) {
          const body = err.error;
          if (body?.message) errorMsg = body.message;
          else if (body?.detail) errorMsg = body.detail;
          else if (typeof body === 'string') errorMsg = body;
        }
        this.mensaje.set(errorMsg);
        this.estado.set('error');
      }
    });
  }

  solicitarReenvio(): void {
    if (!this.emailReenvio || !this.emailReenvio.includes('@')) {
      this.mensajeReenvio.set('Por favor ingresa un correo electrónico válido.');
      return;
    }

    this.reenviando.set(true);
    this.mensajeReenvio.set(null);

    this.authService.reenviarVerificacion(this.emailReenvio).subscribe({
      next: (res) => {
        this.reenviando.set(false);
        this.mensajeReenvio.set(res.mensaje || 'Enlace reenviado. Por favor revisa tu bandeja en Mailtrap.');
      },
      error: (err: unknown) => {
        this.reenviando.set(false);
        let errorMsg = 'Error al intentar reenviar el enlace.';
        if (err instanceof HttpErrorResponse && err.error?.message) {
          errorMsg = err.error.message;
        }
        this.mensajeReenvio.set(errorMsg);
      }
    });
  }

  irAlLogin(): void {
    this.irAccion();
  }

  irAccion(): void {
    if (this.datosRespuesta()?.tipo === 'CLIENTE') {
      const slug = this.datosRespuesta()?.subdominio || 'acmecorp';
      this.router.navigate(['/tienda', slug]);
    } else {
      this.router.navigate(['/login']);
    }
  }
}

