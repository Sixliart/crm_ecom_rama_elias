import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { UsuarioColaborador, UsuarioCreateRequest } from '../models/usuario.models';
import { API_BASE_V1 } from '../util';

const API_URL = `${API_BASE_V1}/admin/usuarios`;

@Injectable({
    providedIn: 'root'
})
export class UsuarioEmpresaService {
    private readonly http = inject(HttpClient);

    getUsuarios(): Observable<UsuarioColaborador[]> {
        return this.http.get<UsuarioColaborador[]>(API_URL);
    }

    crearVendedor(request: UsuarioCreateRequest): Observable<UsuarioColaborador> {
        return this.http.post<UsuarioColaborador>(API_URL, request);
    }

    actualizarUsuario(id: string, request: UsuarioCreateRequest): Observable<UsuarioColaborador> {
        return this.http.put<UsuarioColaborador>(`${API_URL}/${id}`, request);
    }

    eliminarUsuario(id: string): Observable<void> {
        return this.http.delete<void>(`${API_URL}/${id}`);
    }

    toggleEstado(id: string): Observable<UsuarioColaborador> {
        return this.http.patch<UsuarioColaborador>(`${API_URL}/${id}/toggle-activo`, {});
    }
}
