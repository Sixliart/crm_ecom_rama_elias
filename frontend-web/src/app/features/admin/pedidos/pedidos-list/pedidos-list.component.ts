import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { PedidoService } from '../../../../core/services/pedido.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../../core/services/tenant-branding.service';
import { PedidoList, PedidoDetail } from '../../../../core/models/pedido.models';

@Component({
  selector: 'app-pedidos-list',
  standalone: true,
  imports: [CommonModule, FormsModule, TenantCurrencyPipe],
  templateUrl: './pedidos-list.component.html'
})
export class PedidosListComponent implements OnInit {
  private readonly pedidoService = inject(PedidoService);
  protected readonly brandingService = inject(TenantBrandingService);

  // Estados Reactivos
  readonly cargando = signal<boolean>(true);
  readonly errorMsg = signal<string | null>(null);
  readonly pedidos = signal<PedidoList[]>([]);

  // Filtros
  readonly filtroTexto = signal<string>('');
  readonly filtroEstado = signal<string>('TODOS');

  // Modal de Detalle
  readonly modalAbierto = signal<boolean>(false);
  readonly cargandoDetalle = signal<boolean>(false);
  readonly pedidoSeleccionado = signal<PedidoDetail | null>(null);

  // Lista filtrada
  readonly pedidosFiltrados = computed<PedidoList[]>(() => {
    const list = this.pedidos();
    const texto = this.filtroTexto().trim().toLowerCase();
    const estado = this.filtroEstado();

    return list.filter(p => {
      const matchEstado = estado === 'TODOS' || p.estado === estado;
      const matchTexto = !texto || 
        p.numeroPedido.toLowerCase().includes(texto) ||
        (p.clienteNombre && p.clienteNombre.toLowerCase().includes(texto)) ||
        (p.sucursalNombre && p.sucursalNombre.toLowerCase().includes(texto)) ||
        (p.vendedorNombre && p.vendedorNombre.toLowerCase().includes(texto));

      return matchEstado && matchTexto;
    });
  });

  // Métricas calculadas
  readonly totalFacturado = computed<number>(() => {
    return this.pedidos()
      .filter(p => p.estado !== 'CANCELADO')
      .reduce((acc, curr) => acc + (Number(curr.total) || 0), 0);
  });

  readonly conteoCompletados = computed<number>(() => {
    return this.pedidos().filter(p => p.estado === 'COMPLETADO').length;
  });

  readonly conteoPendientes = computed<number>(() => {
    return this.pedidos().filter(p => p.estado === 'PENDIENTE').length;
  });

  ngOnInit(): void {
    this.cargarPedidos();
  }

  cargarPedidos(): void {
    this.cargando.set(true);
    this.errorMsg.set(null);

    this.pedidoService.getPedidos().subscribe({
      next: (data) => {
        this.pedidos.set(data);
        this.cargando.set(false);
      },
      error: (err) => {
        console.error('Error al cargar pedidos:', err);
        this.errorMsg.set('No se pudieron recuperar las órdenes. Verifique la conexión con el servidor.');
        this.cargando.set(false);
      }
    });
  }

  abrirDetalle(pedido: PedidoList): void {
    this.modalAbierto.set(true);
    this.cargandoDetalle.set(true);
    this.pedidoSeleccionado.set(null);

    this.pedidoService.getPedidoPorId(pedido.id).subscribe({
      next: (detalle) => {
        this.pedidoSeleccionado.set(detalle);
        this.cargandoDetalle.set(false);
      },
      error: (err) => {
        console.error('Error al cargar detalle del pedido:', err);
        this.cargandoDetalle.set(false);
      }
    });
  }

  verDetalle(pedido: PedidoList): void {
    this.abrirDetalle(pedido);
  }

  abrirNuevoPedido(): void {
    // Redirige o activa la creación de orden según flujo operativo
  }

  cerrarModal(): void {
    this.modalAbierto.set(false);
    this.pedidoSeleccionado.set(null);
  }

  obtenerBadgeEstado(estado: string): string {
    switch (estado) {
      case 'COMPLETADO': return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'PENDIENTE': return 'bg-amber-50 text-amber-700 border-amber-200';
      case 'CANCELADO': return 'bg-rose-50 text-rose-700 border-rose-200';
      default: return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  }

  obtenerPuntoEstado(estado: string): string {
    switch (estado) {
      case 'COMPLETADO': return 'bg-emerald-500';
      case 'PENDIENTE': return 'bg-amber-500';
      case 'CANCELADO': return 'bg-rose-500';
      default: return 'bg-slate-400';
    }
  }

  obtenerInicial(nombre?: string | null): string {
    if (!nombre || !nombre.trim()) return 'C';
    return nombre.trim()[0].toUpperCase();
  }
}
