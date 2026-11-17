import { TestBed } from '@angular/core/testing';
import { TenantBrandingService, TenantCurrencyPipe } from './tenant-branding.service';

describe('TenantBrandingService y TenantCurrencyPipe', () => {
  let service: TenantBrandingService;
  let pipe: TenantCurrencyPipe;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [TenantBrandingService, TenantCurrencyPipe]
    });
    service = TestBed.inject(TenantBrandingService);
    pipe = TestBed.inject(TenantCurrencyPipe);
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('debe inicializarse con BOB por defecto', () => {
    expect(service.moneda()).toBe('BOB');
  });

  it('formatearMoneda retorna Bs. por defecto', () => {
    expect(service.formatearMoneda(150)).toBe('Bs. 150');
  });

  it('formatearMoneda retorna $ cuando la moneda es USD', () => {
    service.setMoneda('USD');
    expect(service.moneda()).toBe('USD');
    expect(service.formatearMoneda(250)).toBe('$ 250');
  });

  it('formatearMoneda retorna € cuando la moneda es EUR', () => {
    service.setMoneda('EUR');
    expect(service.moneda()).toBe('EUR');
    expect(service.formatearMoneda(99.99)).toBe('€ 99.99');
  });

  it('TenantCurrencyPipe formatea valores numéricos y cadenas correctamente', () => {
    service.setMoneda('BOB');
    expect(pipe.transform(500)).toBe('Bs. 500');
    expect(pipe.transform('1200')).toBe('Bs. 1200');

    service.setMoneda('USD');
    expect(pipe.transform(75)).toBe('$ 75');

    service.setMoneda('EUR');
    expect(pipe.transform(40)).toBe('€ 40');

    expect(pipe.transform(null)).toBe('');
    expect(pipe.transform(undefined)).toBe('');
  });

  it('resetearTemaPorDefecto restablece variables CSS, moneda y limpia localStorage', () => {
    service.setMoneda('USD');
    localStorage.setItem('tenant_brand_primary', '#ff0000');
    localStorage.setItem('tenant_brand_secondary', '#00ff00');
    localStorage.setItem('tenant_theme_custom', '{"colorPrimario":"#ff0000"}');

    service.resetearTemaPorDefecto();

    expect(service.moneda()).toBe('BOB');
    expect(document.documentElement.style.getPropertyValue('--brand-primary')).toBe('#2563eb');
    expect(document.documentElement.style.getPropertyValue('--brand-secondary')).toBe('#0f172a');
    expect(localStorage.getItem('tenant_brand_primary')).toBeNull();
    expect(localStorage.getItem('tenant_brand_secondary')).toBeNull();
    expect(localStorage.getItem('tenant_active_moneda')).toBeNull();
    expect(localStorage.getItem('tenant_theme_custom')).toBeNull();
  });
});
