import { ComponentFixture, TestBed } from '@angular/core/testing';
import { LandingPageComponent } from './landing-page.component';
import { OnboardingService } from '../../../core/services/onboarding.service';
import { of, throwError } from 'rxjs';
import { provideRouter } from '@angular/router';
import { PlanSaaS } from '../../../core/models/tenant.models';

describe('LandingPageComponent', () => {
  let component: LandingPageComponent;
  let fixture: ComponentFixture<LandingPageComponent>;
  let onboardingServiceSpy: jasmine.SpyObj<OnboardingService>;

  const mockPlanes: PlanSaaS[] = [
    { id: 1, nombre: 'Básico', precioMensual: 15.00, limiteUsuarios: 5, limiteProductos: 500, limiteSucursales: 1 },
    { id: 2, nombre: 'Pro', precioMensual: 45.00, limiteUsuarios: 12, limiteProductos: 2500, limiteSucursales: 3 },
    { id: 3, nombre: 'Business', precioMensual: 89.00, limiteUsuarios: 25, limiteProductos: -1, limiteSucursales: -1 },
  ];

  beforeEach(async () => {
    onboardingServiceSpy = jasmine.createSpyObj('OnboardingService', ['getPlanesPublicos']);
    onboardingServiceSpy.getPlanesPublicos.and.returnValue(of(mockPlanes));

    await TestBed.configureTestingModule({
      imports: [LandingPageComponent],
      providers: [
        { provide: OnboardingService, useValue: onboardingServiceSpy },
        provideRouter([]),
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(LandingPageComponent);
    component = fixture.componentInstance;
  });

  it('debe crearse exitosamente', () => {
    fixture.detectChanges();
    expect(component).toBeTruthy();
  });

  it('debe cargar los planes públicos al inicializar', () => {
    expect(component.isLoadingPlanes()).toBeTrue();
    fixture.detectChanges();

    expect(onboardingServiceSpy.getPlanesPublicos).toHaveBeenCalledTimes(1);
    expect(component.planes().length).toBe(3);
    expect(component.isLoadingPlanes()).toBeFalse();
  });

  it('debe manejar error al cargar planes y desactivar loader', () => {
    onboardingServiceSpy.getPlanesPublicos.and.returnValue(throwError(() => new Error('Error de red')));
    component.cargarPlanes();

    expect(component.isLoadingPlanes()).toBeFalse();
    expect(component.planes().length).toBe(0);
  });

  it('debe identificar correctamente el plan intermedio o Pro como destacado', () => {
    expect(component.isPlanDestacado(mockPlanes[1], 1)).toBeTrue();
    expect(component.isPlanDestacado({ id: 9, nombre: 'Plan Pro Max', precioMensual: 50, limiteUsuarios: 10, limiteProductos: 100 }, 0)).toBeTrue();
    expect(component.isPlanDestacado(mockPlanes[0], 0)).toBeFalse();
  });

  it('debe formatear límites de productos correctamente (catálogo ilimitado cuando es -1 o null)', () => {
    expect(component.formatearLimiteProductos(-1)).toBe('Catálogo Ilimitado');
    expect(component.formatearLimiteProductos(null)).toBe('Catálogo Ilimitado');
    expect(component.formatearLimiteProductos(500)).toContain('500');
  });

  it('debe alternar la visibilidad del menú móvil', () => {
    expect(component.mobileMenuOpen()).toBeFalse();
    component.toggleMobileMenu();
    expect(component.mobileMenuOpen()).toBeTrue();
    component.toggleMobileMenu();
    expect(component.mobileMenuOpen()).toBeFalse();
  });

  it('debe renderizar las 3 tarjetas de planes en el template', () => {
    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    const cards = compiled.querySelectorAll('#planes-grid > div');
    expect(cards.length).toBe(3);

    const proCard = compiled.querySelector('#btn-suscribirme-2');
    expect(proCard).toBeTruthy();
    expect(proCard?.textContent).toContain('Suscribirme ahora');
  });
});

