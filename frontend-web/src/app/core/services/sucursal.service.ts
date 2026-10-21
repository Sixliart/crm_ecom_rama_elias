import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Sucursal } from '../models/sucursal.models';

const API_URL = 'http://localhost:8080/api/v1/admin/sucursales';

@Injectable({
    providedIn: 'root'
})
export class SucursalService {
    private readonly http = inject(HttpClient);

    getSucursales(): Observable<Sucursal[]> {
        return this.http.get<Sucursal[]>(API_URL);
    }
}
