import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Rol, Permiso, RolCreateRequest } from '../models/rol.models';
import { API_BASE_V1 } from '../util';

const API_URL = `${API_BASE_V1}/admin/roles`;

@Injectable({
    providedIn: 'root'
})
export class RolService {
    private readonly http = inject(HttpClient);

    getRoles(): Observable<Rol[]> {
        return this.http.get<Rol[]>(API_URL);
    }

    getPermisos(): Observable<Permiso[]> {
        return this.http.get<Permiso[]>(`${API_URL}/permisos`);
    }

    getRol(id: number): Observable<Rol> {
        return this.http.get<Rol>(`${API_URL}/${id}`);
    }

    crearRol(request: RolCreateRequest): Observable<Rol> {
        return this.http.post<Rol>(API_URL, request);
    }

    actualizarRol(id: number, request: RolCreateRequest): Observable<Rol> {
        return this.http.put<Rol>(`${API_URL}/${id}`, request);
    }

    eliminarRol(id: number): Observable<void> {
        return this.http.delete<void>(`${API_URL}/${id}`);
    }
}
