import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Sucursal } from '../models/sucursal.models';
import { API_BASE_V1 } from '../util';

const API_URL = `${API_BASE_V1}/admin/sucursales`;

@Injectable({
    providedIn: 'root'
})
export class SucursalService {
    private readonly http = inject(HttpClient);

    getSucursales(): Observable<Sucursal[]> {
        return this.http.get<Sucursal[]>(API_URL);
    }
}
