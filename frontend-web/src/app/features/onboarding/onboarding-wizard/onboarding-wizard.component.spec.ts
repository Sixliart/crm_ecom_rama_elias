import { ComponentFixture, TestBed } from '@angular/core/testing';
import { OnboardingWizardComponent } from './onboarding-wizard.component';
import { OnboardingService } from '../../../core/services/onboarding.service';
import { of } from 'rxjs';
import { ActivatedRoute, provideRouter, convertToParamMap } from '@angular/router';
import { PlanSaaS } from '../../../core/models/tenant.models';

describe('OnboardingWizardComponent', () => {
  let component: OnboardingWizardComponent;
  let fixture: ComponentFixture<OnboardingWizardComponent>;
  let onboardingServiceSpy: jasmine.SpyObj<OnboardingService>;

  const mockPlanes: PlanSaaS[] = [
    { id: 1, nombre: 'Básico', precioMensual: 15.00, limiteUsuarios: 5, limiteProductos: 500, limiteSucursales: 1 },
    { id: 2, nombre: 'Pro', precioMensual: 45.00, limiteUsuarios: 12, limiteProductos: 2500, limiteSucursales: 3 },
  ];

  beforeEach(async () => {
    onboardingServiceSpy = jasmine.createSpyObj('OnboardingService', [
      'getPlanesPublicos',
      'registrarEmpresa',
      'iniciarPagoQR',
      'verificarEstadoPagoQR',
    ]);
    onboardingServiceSpy.getPlanesPublicos.and.returnValue(of(mockPlanes));

    await TestBed.configureTestingModule({
      imports: [OnboardingWizardComponent],
      providers: [
        provideRouter([]),
        { provide: OnboardingService, useValue: onboardingServiceSpy },
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              queryParamMap: convertToParamMap({ planId: '2' }),
            },
          },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(OnboardingWizardComponent);
    component = fixture.componentInstance;
  });

  it('debe crearse exitosamente', () => {
    fixture.detectChanges();
    expect(component).toBeTruthy();
  });

  it('debe preseleccionar automáticamente el planId proveniente de ActivatedRoute', () => {
    fixture.detectChanges();

    expect(component.planSeleccionado()).toBeTruthy();
    expect(component.planSeleccionado()?.id).toBe(2);
    expect(component.planSeleccionado()?.nombre).toBe('Pro');
    expect(component.paso1Form.get('planSaaSId')?.value).toBe(2);
  });

  it('debe permitir cambiar de plan volviendo al paso 2', () => {
    fixture.detectChanges();
    component.cambiarPlan();
    expect(component.pasoActual()).toBe(2);
  });

  it('debe avanzar directo al checkout si el plan ya está preseleccionado', () => {
    fixture.detectChanges();
    component.paso1Form.patchValue({
      nombreComercial: 'Tech Solutions SAC',
      subdominio: 'techsolutions',
      adminNombreCompleto: 'Admin Usuario',
      adminEmail: 'admin@techsolutions.com',
      adminPassword: 'Password123!',
    });

    component.avanzarPaso1();
    expect(component.pasoActual()).toBe(3);
  });
});
