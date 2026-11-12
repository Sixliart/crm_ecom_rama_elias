import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, Router } from '@angular/router';
import { OnboardingService } from '../../../core/services/onboarding.service';
import { PlanSaaS } from '../../../core/models/tenant.models';

@Component({
  selector: 'app-landing-page',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './landing-page.component.html',
  styleUrls: ['./landing-page.component.css']
})
export class LandingPageComponent implements OnInit {
  private readonly onboardingService = inject(OnboardingService);
  private readonly router = inject(Router);

  readonly planes = signal<PlanSaaS[]>([]);
  readonly isLoadingPlanes = signal<boolean>(true);
  readonly mobileMenuOpen = signal<boolean>(false);

  ngOnInit(): void {
    this.cargarPlanes();
  }

  cargarPlanes(): void {
    this.isLoadingPlanes.set(true);
    this.onboardingService.getPlanesPublicos().subscribe({
      next: (planes) => {
        this.planes.set(planes);
        this.isLoadingPlanes.set(false);
      },
      error: (error) => {
        console.error('Error al cargar planes públicos:', error);
        this.isLoadingPlanes.set(false);
      }
    });
  }

  formatearPrecio(precio: number): string {
    return new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' }).format(precio);
  }

  formatearLimiteUsuarios(limite: number | null | undefined): string {
    if (limite === -1 || limite === null || limite === undefined) {
      return 'Usuarios internos ilimitados';
    }
    return `${limite} ${limite === 1 ? 'usuario interno' : 'usuarios internos'}`;
  }

  formatearLimiteProductos(limite: number | null | undefined): string {
    if (limite === -1 || limite === null || limite === undefined) {
      return 'Catálogo Ilimitado';
    }
    return `Hasta ${limite.toLocaleString('es-PE')} productos`;
  }

  formatearSucursales(limite: number | null | undefined, index: number): string {
    if (limite !== undefined && limite !== null) {
      if (limite === -1) {
        return 'Sucursales ilimitadas';
      }
      return `${limite} ${limite === 1 ? 'sucursal' : 'sucursales'}`;
    }
    if (index === 0) return '1 sucursal';
    if (index === 1) return 'Hasta 3 sucursales';
    return 'Sucursales ilimitadas';
  }

  isPlanDestacado(plan: PlanSaaS, index: number): boolean {
    return plan.nombre.toLowerCase().includes('pro') || index === 1;
  }

  toggleMobileMenu(): void {
    this.mobileMenuOpen.update(v => !v);
  }

  scrollToSection(sectionId: string): void {
    this.mobileMenuOpen.set(false);
    const element = document.getElementById(sectionId);
    if (element) {
      element.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  }
}

