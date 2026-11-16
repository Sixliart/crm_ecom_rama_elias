import {
  Directive,
  ElementRef,
  Input,
  Renderer2,
  effect,
  inject
} from '@angular/core';
import { PermisoCampoService } from '../services/permiso-campo.service';

/**
 * Directiva para ocultar o deshabilitar elementos del DOM e inputs de formulario
 * en función de los permisos a nivel de campo del usuario actual (/me).
 *
 * <p>Uso en template:
 * {@code <input type="number" [campoProtegido]="'producto.precioCosto'" ... />}
 * {@code <div [campoProtegido]="'cliente.telefono'">...</div>}
 * </p>
 */
@Directive({
  selector: '[campoProtegido],[appCampoProtegido]',
  standalone: true
})
export class CampoProtegidoDirective {
  private readonly el = inject(ElementRef);
  private readonly renderer = inject(Renderer2);
  private readonly permisoService = inject(PermisoCampoService);

  @Input('campoProtegido')
  set campoProtegido(val: string) {
    if (val) {
      this.clave = val;
      this.aplicarPermisos();
    }
  }

  @Input('appCampoProtegido')
  set appCampoProtegido(val: string) {
    if (val) {
      this.clave = val;
      this.aplicarPermisos();
    }
  }

  clave!: string;

  constructor() {
    effect(() => {
      // Reacciona automáticamente ante cualquier cambio en misPermisos()
      this.permisoService.misPermisos();
      this.aplicarPermisos();
    });
  }

  private aplicarPermisos(): void {
    if (!this.clave) return;

    const nativeEl = this.el.nativeElement;
    const isInput =
      nativeEl.tagName === 'INPUT' ||
      nativeEl.tagName === 'SELECT' ||
      nativeEl.tagName === 'TEXTAREA' ||
      nativeEl.tagName === 'BUTTON';

    if (this.permisoService.esOculto(this.clave)) {
      // Ocultar completamente el elemento
      this.renderer.setStyle(nativeEl, 'display', 'none');
      if (isInput) {
        this.renderer.setProperty(nativeEl, 'disabled', true);
      }
    } else if (this.permisoService.esSoloLectura(this.clave)) {
      // Mostrar pero en modo solo lectura deshabilitado
      this.renderer.removeStyle(nativeEl, 'display');
      if (isInput) {
        this.renderer.setProperty(nativeEl, 'disabled', true);
        this.renderer.setProperty(nativeEl, 'readOnly', true);
        this.renderer.addClass(nativeEl, 'bg-slate-100');
        this.renderer.addClass(nativeEl, 'cursor-not-allowed');
        this.renderer.addClass(nativeEl, 'opacity-80');
      }
    } else {
      // Permiso de EDICIÓN concedido
      this.renderer.removeStyle(nativeEl, 'display');
      if (isInput) {
        this.renderer.setProperty(nativeEl, 'disabled', false);
        this.renderer.setProperty(nativeEl, 'readOnly', false);
        this.renderer.removeClass(nativeEl, 'bg-slate-100');
        this.renderer.removeClass(nativeEl, 'cursor-not-allowed');
        this.renderer.removeClass(nativeEl, 'opacity-80');
      }
    }
  }
}

