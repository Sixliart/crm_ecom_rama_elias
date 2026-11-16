#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Generador de Datos de Demostración para CRM & eCommerce SaaS Multi-Tenant.
Produce 3 archivos CSV independientes y reproducibles en /demo-data:
  1. tienda_electrodomesticos.csv
  2. tienda_ropa.csv
  3. tienda_zapatos.csv

Cumple estrictamente con docs/formato-importacion.md y las reglas de validación
de ImportacionMasivaService en backend-core.
"""

import argparse
import csv
import datetime
import math
import os
import random
from pathlib import Path

# ─────────────────────────────────────────────────────────────────────────────
# CONSTANTES Y ENCABEZADOS DEL CSV
# ─────────────────────────────────────────────────────────────────────────────

CSV_HEADERS = [
    "entidad", "ref", "ref_padre", "ref_categoria", "ref_cliente", "ref_vendedor",
    "ref_venta", "ref_producto", "nombre", "descripcion", "sku", "precio", "costo",
    "stock", "ci_nit", "email", "telefono", "cargo", "salario", "fecha", "numero_pedido",
    "total", "monto", "estado", "metodo_pago", "canal_origen", "cantidad",
    "precio_unitario", "subtotal", "activo"
]

METODOS_PAGO = ["EFECTIVO", "TARJETA", "QR", "TRANSFERENCIA"]
METODOS_PAGO_PESOS = [0.40, 0.25, 0.25, 0.10]

ESTADOS_VENTA = ["COMPLETADO", "PENDIENTE", "ENVIADO", "CANCELADO"]
ESTADOS_VENTA_PESOS = [0.86, 0.05, 0.05, 0.04]

CANALES_ORIGEN = ["POS", "WEB"]
CANALES_ORIGEN_PESOS = [0.70, 0.30]

# ─────────────────────────────────────────────────────────────────────────────
# CATÁLOGOS BASE POR TIENDA
# ─────────────────────────────────────────────────────────────────────────────

DATA_ELECTRODOMESTICOS = {
    "store_code": "ELEC",
    "store_name": "ElectroHogar Bolivia",
    "categories": [
        {"ref": "CAT-ELEC-01", "name": "Refrigeración", "parent": None, "desc": "Refrigeradores, freezers y frigobares de última generación"},
        {"ref": "CAT-ELEC-01-01", "name": "Refrigeradores No Frost", "parent": "CAT-ELEC-01", "desc": "Refrigeradores de 2 puertas y side by side con tecnología No Frost"},
        {"ref": "CAT-ELEC-01-02", "name": "Frigobares y Enfriadores", "parent": "CAT-ELEC-01", "desc": "Frigobares compactos ideales para oficina y habitaciones"},
        {"ref": "CAT-ELEC-01-03", "name": "Congeladores Horizontales", "parent": "CAT-ELEC-01", "desc": "Freezers de pozo de alta capacidad para congelación profunda"},

        {"ref": "CAT-ELEC-02", "name": "Lavado y Secado", "parent": None, "desc": "Lavadoras automáticas, secadoras y lavasecadoras"},
        {"ref": "CAT-ELEC-02-01", "name": "Lavadoras Automáticas", "parent": "CAT-ELEC-02", "desc": "Lavadoras de carga frontal y superior con motor Inverter"},
        {"ref": "CAT-ELEC-02-02", "name": "Secadoras de Ropa", "parent": "CAT-ELEC-02", "desc": "Secadoras de calor por condensación y ventilación"},
        {"ref": "CAT-ELEC-02-03", "name": "Lavasecadoras Inverter", "parent": "CAT-ELEC-02", "desc": "Equipos combinados 2 en 1 con ahorro energético"},

        {"ref": "CAT-ELEC-03", "name": "Cocción y Hornos", "parent": None, "desc": "Cocinas a gas, hornos empotrados y microondas"},
        {"ref": "CAT-ELEC-03-01", "name": "Cocinas a Gas 4 y 6 Quemadores", "parent": "CAT-ELEC-03", "desc": "Cocinas domésticas con horno autolimpiante y encendido eléctrico"},
        {"ref": "CAT-ELEC-03-02", "name": "Hornos Empotrables", "parent": "CAT-ELEC-03", "desc": "Hornos eléctricos y convección para empotrar en mueble"},
        {"ref": "CAT-ELEC-03-03", "name": "Hornos Microondas", "parent": "CAT-ELEC-03", "desc": "Microondas digitales con grill y descongelado rápido"},

        {"ref": "CAT-ELEC-04", "name": "Climatización y Ventilación", "parent": None, "desc": "Aires acondicionados y calefactores ambientales"},
        {"ref": "CAT-ELEC-04-01", "name": "Aires Acondicionados Split", "parent": "CAT-ELEC-04", "desc": "Split frío/calor inverter 12000 a 24000 BTU"},
        {"ref": "CAT-ELEC-04-02", "name": "Calefactores y Termoventiladores", "parent": "CAT-ELEC-04", "desc": "Calefactores cerámicos y radiadores para invierno"},
        {"ref": "CAT-ELEC-04-03", "name": "Ventiladores de Torre y Pedestal", "parent": "CAT-ELEC-04", "desc": "Ventiladores silenciosos con control remoto"},

        {"ref": "CAT-ELEC-05", "name": "Pequeños Electrodomésticos", "parent": None, "desc": "Electrodomésticos para cocina y desayunos"},
        {"ref": "CAT-ELEC-05-01", "name": "Freidoras de Aire Digitales", "parent": "CAT-ELEC-05", "desc": "Air fryers sin aceite con pantalla táctil"},
        {"ref": "CAT-ELEC-05-02", "name": "Licuadoras y Procesadores", "parent": "CAT-ELEC-05", "desc": "Licuadoras de alta potencia con vaso de vidrio"},
        {"ref": "CAT-ELEC-05-03", "name": "Cafeteras y Teteras Eléctricas", "parent": "CAT-ELEC-05", "desc": "Cafeteras expreso italianas y teteras de acero"},

        {"ref": "CAT-ELEC-06", "name": "Televisores y Entretenimiento", "parent": None, "desc": "Smart TVs 4K y sistemas de audio para el hogar"},
        {"ref": "CAT-ELEC-06-01", "name": "Smart TV 4K UHD", "parent": "CAT-ELEC-06", "desc": "Pantallas LED y QLED de 43 a 75 pulgadas"},
        {"ref": "CAT-ELEC-06-02", "name": "Barras de Sonido y Teatros en Casa", "parent": "CAT-ELEC-06", "desc": "Soundbars con subwoofer inalámbrico y Dolby Atmos"},

        {"ref": "CAT-ELEC-07", "name": "Aspirado y Cuidado del Hogar", "parent": None, "desc": "Aspiradoras robot y planchas de vapor"},
        {"ref": "CAT-ELEC-07-01", "name": "Aspiradoras Robot y Verticales", "parent": "CAT-ELEC-07", "desc": "Aspiradoras inteligentes con mapeo láser y filtro HEPA"},
        {"ref": "CAT-ELEC-07-02", "name": "Planchas y Centros de Planchado", "parent": "CAT-ELEC-07", "desc": "Planchas a vapor con suela de cerámica antiadherente"},

        {"ref": "CAT-ELEC-08", "name": "Cuidado Personal Eléctrico", "parent": None, "desc": "Afeitadoras, secadores y cortadoras de cabello"},
        {"ref": "CAT-ELEC-08-01", "name": "Secadores y Alisadoras de Cabello", "parent": "CAT-ELEC-08", "desc": "Secadores profesionales con tecnología iónica"},
        {"ref": "CAT-ELEC-08-02", "name": "Afeitadoras y Cortadoras de Barba", "parent": "CAT-ELEC-08", "desc": "Máquinas recargables resistentes al agua"},
    ],
    "sellers": [
        {"ref": "VEN-ELEC-01", "name": "Carlos Eduardo Gutierrez Quispe", "email": "carlos.gutierrez.elec@example.com", "phone": "+591 71201101", "cargo": "Jefe de Ventas Electro", "salario": 5200.0, "weight": 0.38},
        {"ref": "VEN-ELEC-02", "name": "Mariana Belen Flores Torrez", "email": "mariana.flores.elec@example.com", "phone": "+591 71201102", "cargo": "Asesora Senior Línea Blanca", "salario": 4400.0, "weight": 0.27},
        {"ref": "VEN-ELEC-03", "name": "Jorge Luis Mendoza Vargas", "email": "jorge.mendoza.elec@example.com", "phone": "+591 71201103", "cargo": "Ejecutivo Comercial Audio/Video", "salario": 3600.0, "weight": 0.18},
        {"ref": "VEN-ELEC-04", "name": "Paola Andrea Suarez Rojas", "email": "paola.suarez.elec@example.com", "phone": "+591 71201104", "cargo": "Asesora Pequeños Electrodomésticos", "salario": 2900.0, "weight": 0.12},
        {"ref": "VEN-ELEC-05", "name": "Roberto Carlos Morales Ramos", "email": "roberto.morales.elec@example.com", "phone": "+591 71201105", "cargo": "Vendedor Junior Piso", "salario": 2400.0, "weight": 0.05},
    ],
    "first_names": ["Rodrigo", "Patricia", "Gustavo", "Claudia", "Marcelo", "Daniela", "Hugo", "Veronica", "Ramiro", "Sonia", "Oscar", "Beatriz", "Raul", "Silvia", "Alvaro", "Lorena", "Edwin", "Monica", "Sergio", "Jessica"],
    "last_names_1": ["Choque", "Condori", "Mamani", "Quispe", "Flores", "Villca", "Chavez", "Aguilar", "Apaza", "Huanca", "Ticona", "Canaviri", "Colque", "Laura", "Copa"],
    "last_names_2": ["Aruquipa", "Callisaya", "Poma", "Tarqui", "Yujra", "Aliaga", "Marca", "Tola", "Quenta", "Limachi", "Cachi", "Nina", "Chura", "Vargas", "Rios"],
    "cities": ["Santa Cruz de la Sierra", "La Paz", "Cochabamba", "El Alto", "Tarija", "Sucre", "Oruro", "Potosí", "Trinidad", "Cobija"],
}

DATA_ROPA = {
    "store_code": "ROPA",
    "store_name": "Moda & Estilo Bolivia",
    "categories": [
        {"ref": "CAT-ROPA-01", "name": "Moda Hombre", "parent": None, "desc": "Prendas casuales y formales para caballeros"},
        {"ref": "CAT-ROPA-01-01", "name": "Camisas y Polos Masculinos", "parent": "CAT-ROPA-01", "desc": "Camisas de vestir, manga corta y polos de piqué"},
        {"ref": "CAT-ROPA-01-02", "name": "Pantalones y Jeans Hombre", "parent": "CAT-ROPA-01", "desc": "Jeans corte recto, slim y pantalones chinos"},
        {"ref": "CAT-ROPA-01-03", "name": "Chaquetas y Blazers Masculinos", "parent": "CAT-ROPA-01", "desc": "Sacos formales y chaquetas casuales de media estación"},

        {"ref": "CAT-ROPA-02", "name": "Moda Mujer", "parent": None, "desc": "Colección completa de ropa femenina de tendencia"},
        {"ref": "CAT-ROPA-02-01", "name": "Blusas y Tops Femeninos", "parent": "CAT-ROPA-02", "desc": "Blusas estampadas, camisas de lino y tops elegantes"},
        {"ref": "CAT-ROPA-02-02", "name": "Jeans y Pantalones Mujer", "parent": "CAT-ROPA-02", "desc": "Jeans tiro alto, palazzo y pantalones de vestir"},
        {"ref": "CAT-ROPA-02-03", "name": "Faldas y Shorts Femeninos", "parent": "CAT-ROPA-02", "desc": "Faldas midi, plisadas y shorts de mezclilla"},

        {"ref": "CAT-ROPA-03", "name": "Vestidos y Alta Costura", "parent": None, "desc": "Vestidos de noche, fiesta y cóctel"},
        {"ref": "CAT-ROPA-03-01", "name": "Vestidos Casuales y de Verano", "parent": "CAT-ROPA-03", "desc": "Vestidos frescos de algodón y estampados florales"},
        {"ref": "CAT-ROPA-03-02", "name": "Vestidos de Fiesta y Gala", "parent": "CAT-ROPA-03", "desc": "Vestidos largos de noche con detalles elegantes"},
        {"ref": "CAT-ROPA-03-03", "name": "Trajes Sastre y Conjuntos", "parent": "CAT-ROPA-03", "desc": "Conjuntos ejecutivos de dos piezas para oficina"},

        {"ref": "CAT-ROPA-04", "name": "Ropa Deportiva y Activewear", "parent": None, "desc": "Prendas técnicas para entrenamiento y gimnasio"},
        {"ref": "CAT-ROPA-04-01", "name": "Poleras y Tops Dry-Fit", "parent": "CAT-ROPA-04", "desc": "Poleras transpirables de secado ultrarrápido"},
        {"ref": "CAT-ROPA-04-02", "name": "Licras y Calzas Deportivas", "parent": "CAT-ROPA-04", "desc": "Calzas de compresión con pretina anatómica"},
        {"ref": "CAT-ROPA-04-03", "name": "Buzos y Conjuntos Térmicos", "parent": "CAT-ROPA-04", "desc": "Conjuntos deportivos para running y outdoor"},

        {"ref": "CAT-ROPA-05", "name": "Abrigos y Ropa de Invierno", "parent": None, "desc": "Chompas de lana, parkas y chamarras térmicas"},
        {"ref": "CAT-ROPA-05-01", "name": "Chompas y Suéteres de Punto", "parent": "CAT-ROPA-05", "desc": "Chompas de alpaca y lana acrílica cuello redondo"},
        {"ref": "CAT-ROPA-05-02", "name": "Casacas Acolchadas y Parkas", "parent": "CAT-ROPA-05", "desc": "Parkas impermeables con forro térmico y capucha"},
        {"ref": "CAT-ROPA-05-03", "name": "Sobretodos y Gabardinas", "parent": "CAT-ROPA-05", "desc": "Abrigos clásicos de paño y gabardinas ejecutivas"},

        {"ref": "CAT-ROPA-06", "name": "Ropa Infantil y Juvenil", "parent": None, "desc": "Moda cómoda y resistente para niños y niñas"},
        {"ref": "CAT-ROPA-06-01", "name": "Conjuntos para Bebés y Toddlers", "parent": "CAT-ROPA-06", "desc": "Bodies 100% algodón hipoalergénico y enterizos"},
        {"ref": "CAT-ROPA-06-02", "name": "Ropa para Niños y Niñas", "parent": "CAT-ROPA-06", "desc": "Poleras estampadas, bermudas y jardineras"},

        {"ref": "CAT-ROPA-07", "name": "Ropa Interior y Pijamas", "parent": None, "desc": "Prendas íntimas y ropa de descanso confortable"},
        {"ref": "CAT-ROPA-07-01", "name": "Pijamas y Ropa de Descanso", "parent": "CAT-ROPA-07", "desc": "Pijamas de franela y satén de 2 piezas"},
        {"ref": "CAT-ROPA-07-02", "name": "Ropa Íntima y Básicos", "parent": "CAT-ROPA-07", "desc": "Boxers, brasieres y packs de calcetines de algodón"},

        {"ref": "CAT-ROPA-08", "name": "Accesorios y Complementos", "parent": None, "desc": "Cinturones, bufandas, pañuelos y gorros"},
        {"ref": "CAT-ROPA-08-01", "name": "Cinturones y Billeteras de Cuero", "parent": "CAT-ROPA-08", "desc": "Cinturones reversibles de cuero genuino"},
        {"ref": "CAT-ROPA-08-02", "name": "Bufandas, Guantes y Sombreros", "parent": "CAT-ROPA-08", "desc": "Accesorios tejidos para complementar tu estilo"},
    ],
    "sellers": [
        {"ref": "VEN-ROPA-01", "name": "Sofia Valeria Morales Justiniano", "email": "sofia.morales.ropa@example.com", "phone": "+591 72102201", "cargo": "Encargada de Tienda Moda", "salario": 5100.0, "weight": 0.38},
        {"ref": "VEN-ROPA-02", "name": "Alejandro David Paredes Baldivieso", "email": "alejandro.paredes.ropa@example.com", "phone": "+591 72102202", "cargo": "Asesor Senior Vestuario Masculino", "salario": 4300.0, "weight": 0.27},
        {"ref": "VEN-ROPA-03", "name": "Lucia Fernanda Castro Salvatierra", "email": "lucia.castro.ropa@example.com", "phone": "+591 72102203", "cargo": "Estilista Comercial Damas", "salario": 3500.0, "weight": 0.18},
        {"ref": "VEN-ROPA-04", "name": "Diego Ignacio Ortiz Montero", "email": "diego.ortiz.ropa@example.com", "phone": "+591 72102204", "cargo": "Asesor Línea Deportiva y Casual", "salario": 2800.0, "weight": 0.12},
        {"ref": "VEN-ROPA-05", "name": "Valeria Noemi Soliz Aguilera", "email": "valeria.soliz.ropa@example.com", "phone": "+591 72102205", "cargo": "Atención al Cliente y Caja", "salario": 2350.0, "weight": 0.05},
    ],
    "first_names": ["Fernando", "Valeria", "Mauricio", "Camila", "Andres", "Natalia", "Cristian", "Fabiana", "Leonardo", "Adriana", "Guillermo", "Estefania", "Ricardo", "Gabriela", "Felipe", "Vanessa", "Gonzalo", "Carla", "Manuel", "Melanie"],
    "last_names_1": ["Gutierrez", "Paz", "Rios", "Soliz", "Suarez", "Alarcon", "Baldivieso", "Justiniano", "Salvatierra", "Montero", "Aguilera", "Cabrera", "Maldonado", "Roca", "Barba"],
    "last_names_2": ["Zeballos", "Ugarte", "Villanueva", "Montano", "Camacho", "Velasco", "Terrazas", "Saavedra", "Peñaranda", "Ribera", "Antelo", "Daza", "Lozada", "Hurtado", "Castedo"],
    "cities": ["Santa Cruz de la Sierra", "Cochabamba", "La Paz", "Tarija", "Sucre", "Montero", "El Alto", "Trinidad", "Riberalta", "Yacuiba"],
}

DATA_ZAPATOS = {
    "store_code": "ZAP",
    "store_name": "Calzados & Pasos Bolivia",
    "categories": [
        {"ref": "CAT-ZAP-01", "name": "Calzado Deportivo y Running", "parent": None, "desc": "Zapatillas deportivas para entrenamiento, running y cancha"},
        {"ref": "CAT-ZAP-01-01", "name": "Zapatillas de Running", "parent": "CAT-ZAP-01", "desc": "Calzado con amortiguación de aire y espuma reactiva"},
        {"ref": "CAT-ZAP-01-02", "name": "Zapatillas de Training y Gym", "parent": "CAT-ZAP-01", "desc": "Zapatillas con suela plana y soporte lateral reforzado"},
        {"ref": "CAT-ZAP-01-03", "name": "Calzado para Fútbol y Futsal", "parent": "CAT-ZAP-01", "desc": "Chuteras para césped natural, sintético y suela lisa"},

        {"ref": "CAT-ZAP-02", "name": "Calzado Formal Hombre", "parent": None, "desc": "Zapatos elegantes de cuero para caballeros y oficina"},
        {"ref": "CAT-ZAP-02-01", "name": "Zapatos Oxford Clásicos", "parent": "CAT-ZAP-02", "desc": "Zapatos de cuero vacuno con puntera recta y cordones cerrados"},
        {"ref": "CAT-ZAP-02-02", "name": "Mocasines y Loafers", "parent": "CAT-ZAP-02", "desc": "Mocasines sin pasadores con antifaz o borlas en cuero"},
        {"ref": "CAT-ZAP-02-03", "name": "Zapatos Derby y Monkstrap", "parent": "CAT-ZAP-02", "desc": "Zapatos formales de doble hebilla y cordón abierto"},

        {"ref": "CAT-ZAP-03", "name": "Calzado Formal y Fiesta Mujer", "parent": None, "desc": "Tacones altos, stilettos y calzado elegante de gala"},
        {"ref": "CAT-ZAP-03-01", "name": "Stilettos y Tacones Finos", "parent": "CAT-ZAP-03", "desc": "Tacones de 7 a 10 cm con punta afilada y charol brillante"},
        {"ref": "CAT-ZAP-03-02", "name": "Pumps y Tacón Bloque", "parent": "CAT-ZAP-03", "desc": "Zapatos de tacón ancho ideales para jornadas de oficina"},
        {"ref": "CAT-ZAP-03-03", "name": "Sandalias Elegantes de Tacón", "parent": "CAT-ZAP-03", "desc": "Sandalias con tiras finas y hebillas metálicas para eventos"},

        {"ref": "CAT-ZAP-04", "name": "Calzado Casual y Sneakers", "parent": None, "desc": "Zapatillas urbanas y calzado relajado para el día a día"},
        {"ref": "CAT-ZAP-04-01", "name": "Sneakers Urbanos de Cuero", "parent": "CAT-ZAP-04", "desc": "Zapatillas minimalistas blancas y suela de caucho natural"},
        {"ref": "CAT-ZAP-04-02", "name": "Zapatillas Slip-On y Lona", "parent": "CAT-ZAP-04", "desc": "Calzado cómodo sin cordones para uso diario ligero"},
        {"ref": "CAT-ZAP-04-03", "name": "Alpargatas y Espadrilles", "parent": "CAT-ZAP-04", "desc": "Calzado de lona con suela de yute trenzado"},

        {"ref": "CAT-ZAP-05", "name": "Botas y Botines", "parent": None, "desc": "Botas de cuero, trekking y botines para toda estación"},
        {"ref": "CAT-ZAP-05-01", "name": "Botines Chelsea y Casuales", "parent": "CAT-ZAP-05", "desc": "Botines con elástico lateral en gamuza y cuero graso"},
        {"ref": "CAT-ZAP-05-02", "name": "Botas Montañeras y Trekking", "parent": "CAT-ZAP-05", "desc": "Botas impermeables con suela antideslizante todoterreno"},
        {"ref": "CAT-ZAP-05-03", "name": "Botas Altas de Vestir", "parent": "CAT-ZAP-05", "desc": "Botas de caña alta hasta la rodilla para mujer"},

        {"ref": "CAT-ZAP-06", "name": "Sandalias y Calzado de Verano", "parent": None, "desc": "Sandalias planas, de plataforma y calzado abierto"},
        {"ref": "CAT-ZAP-06-01", "name": "Sandalias Planas Cómodas", "parent": "CAT-ZAP-06", "desc": "Sandalias con plantilla anatómica de corcho y cuero"},
        {"ref": "CAT-ZAP-06-02", "name": "Sandalias de Plataforma", "parent": "CAT-ZAP-06", "desc": "Plataformas livianas en cuña de esparto"},
        {"ref": "CAT-ZAP-06-03", "name": "Chancletas y Ojotas Playeras", "parent": "CAT-ZAP-06", "desc": "Calzado de goma ergonómica para piscina y descanso"},

        {"ref": "CAT-ZAP-07", "name": "Calzado Infantil y Escolar", "parent": None, "desc": "Zapatos escolares resistentes y zapatillas para niños"},
        {"ref": "CAT-ZAP-07-01", "name": "Zapatos Escolares de Cuero", "parent": "CAT-ZAP-07", "desc": "Zapatos negros y marrones con puntera reforzada y velcro"},
        {"ref": "CAT-ZAP-07-02", "name": "Zapatillas Infantiles con Luces", "parent": "CAT-ZAP-07", "desc": "Calzado lúdico con suelas luminosas y diseños divertidos"},

        {"ref": "CAT-ZAP-08", "name": "Calzado de Seguridad y Trabajo", "parent": None, "desc": "Botas industriales con certificación de protección"},
        {"ref": "CAT-ZAP-08-01", "name": "Botas con Puntera de Acero", "parent": "CAT-ZAP-08", "desc": "Botas con casquillo de protección contra impactos pesados"},
        {"ref": "CAT-ZAP-08-02", "name": "Zapatos Dieléctricos Industriales", "parent": "CAT-ZAP-08", "desc": "Calzado con aislamiento eléctrico y resistencia a hidrocarburos"},
    ],
    "sellers": [
        {"ref": "VEN-ZAP-01", "name": "Gabriel Marcelo Encinas Coca", "email": "gabriel.encinas.zap@example.com", "phone": "+591 73103301", "cargo": "Gerente de Calzado Deportivo", "salario": 5300.0, "weight": 0.38},
        {"ref": "VEN-ZAP-02", "name": "Camila Andrea Torrez Guzman", "email": "camila.torrez.zap@example.com", "phone": "+591 73103302", "cargo": "Especialista Calzado Femenino", "salario": 4450.0, "weight": 0.27},
        {"ref": "VEN-ZAP-03", "name": "Mateo Sebastian Claure Dorado", "email": "mateo.claure.zap@example.com", "phone": "+591 73103303", "cargo": "Asesor Calzado Formal e Industrial", "salario": 3550.0, "weight": 0.18},
        {"ref": "VEN-ZAP-04", "name": "Natalia Daniela Barrientos Cespedes", "email": "natalia.barrientos.zap@example.com", "phone": "+591 73103304", "cargo": "Vendedora Calzado Casual y Niños", "salario": 2850.0, "weight": 0.12},
        {"ref": "VEN-ZAP-05", "name": "Joaquin Ignacio Dorado Pinto", "email": "joaquin.dorado.zap@example.com", "phone": "+591 73103305", "cargo": "Asistente de Piso y Almacén", "salario": 2400.0, "weight": 0.05},
    ],
    "first_names": ["Marcelo", "Gabriela", "Mateo", "Flavia", "Sebastian", "Renata", "Joaquin", "Luciana", "Ignacio", "Fabrizio", "Micaela", "Benjamin", "Constanza", "Agustin", "Florencia", "Emilio", "Romina", "Mariano", "Belén", "Lucio"],
    "last_names_1": ["Encinas", "Coca", "Torrez", "Guzman", "Claure", "Barrientos", "Cespedes", "Dorado", "Pinto", "Añez", "Cronenbold", "Vaca", "Justiniano", "Landivar", "Peredo"],
    "last_names_2": ["Mercado", "Saucedo", "Borda", "Rivas", "Alvarez", "Castellon", "Peralta", "Solares", "Cuellar", "Bustamante", "Salinas", "Arce", "Ceballos", "Galarza", "Pacheco"],
    "cities": ["Santa Cruz de la Sierra", "La Paz", "Cochabamba", "Sucre", "Tarija", "Oruro", "Potosí", "Bermejo", "Montero", "Villamontes"],
}


# ─────────────────────────────────────────────────────────────────────────────
# GENERADOR DE PRODUCTOS ESPECÍFICOS POR DOMINIO (~100 PRODUCTOS CADA TIENDA)
# ─────────────────────────────────────────────────────────────────────────────

def build_products_electrodomesticos():
    items = []
    # (nombre, subcat_ref, precio, costo, marca)
    raw = [
        # Refrigeración
        ("Refrigerador French Door Samsung 650L Inverter", "CAT-ELEC-01-01", 8499.00, 5500.00, "Samsung"),
        ("Refrigerador Top Mount LG 420L DoorCooling", "CAT-ELEC-01-01", 4699.00, 3100.00, "LG"),
        ("Refrigerador Side by Side Whirlpool 580L Acero", "CAT-ELEC-01-01", 6899.00, 4400.00, "Whirlpool"),
        ("Refrigerador Combi Bosch 350L No Frost Gris", "CAT-ELEC-01-01", 5299.00, 3500.00, "Bosch"),
        ("Refrigerador Bottom Freezer Electrolux 400L", "CAT-ELEC-01-01", 4999.00, 3250.00, "Electrolux"),
        ("Frigobar Midea 93L con Congelador Superior", "CAT-ELEC-01-02", 1199.00, 780.00, "Midea"),
        ("Frigobar Daewoo Retro 120L Rojo Brillante", "CAT-ELEC-01-02", 1599.00, 1020.00, "Daewoo"),
        ("Frigobar Puerta Vidrio Exhibidor 110L", "CAT-ELEC-01-02", 1850.00, 1200.00, "Consul"),
        ("Congelador Horizontal Whirlpool 300L Doble Acción", "CAT-ELEC-01-03", 3199.00, 2100.00, "Whirlpool"),
        ("Congelador Horizontal Midea 200L Canastillo", "CAT-ELEC-01-03", 2299.00, 1500.00, "Midea"),
        ("Freezer Vertical Inverter Bosch 240L 6 Cajones", "CAT-ELEC-01-03", 4299.00, 2800.00, "Bosch"),

        # Lavado y Secado
        ("Lavadora Carga Frontal LG 14kg AI DD Vapor", "CAT-ELEC-02-01", 4899.00, 3150.00, "LG"),
        ("Lavadora Carga Superior Samsung 19kg Wobble", "CAT-ELEC-02-01", 4199.00, 2700.00, "Samsung"),
        ("Lavadora Carga Superior Whirlpool 17kg Xpert", "CAT-ELEC-02-01", 3799.00, 2450.00, "Whirlpool"),
        ("Lavadora Automática Bosch 9kg Serie 6 Silenciosa", "CAT-ELEC-02-01", 4599.00, 3000.00, "Bosch"),
        ("Lavadora Económica Midea 11kg Pulsador Doble", "CAT-ELEC-02-01", 2399.00, 1550.00, "Midea"),
        ("Secadora de Ropa por Calor Whirlpool 18kg Gas", "CAT-ELEC-02-02", 4299.00, 2800.00, "Whirlpool"),
        ("Secadora Eléctrica Frontal Electrolux 8kg Condensación", "CAT-ELEC-02-02", 3499.00, 2250.00, "Electrolux"),
        ("Lavasecadora Inverter Samsung 11kg / 7kg EcoBubble", "CAT-ELEC-02-03", 5999.00, 3900.00, "Samsung"),
        ("Lavasecadora Inverter LG 12kg / 8kg TurboWash", "CAT-ELEC-02-03", 6499.00, 4200.00, "LG"),
        ("Lavasecadora Slim Midea 8kg / 5kg Espacio Compacto", "CAT-ELEC-02-03", 3899.00, 2500.00, "Midea"),

        # Cocción y Hornos
        ("Cocina a Gas 6 Hornillas Mabe Encendido Eléctrico", "CAT-ELEC-03-01", 3299.00, 2150.00, "Mabe"),
        ("Cocina a Gas 4 Hornillas Bosch Inox Tapa Vidrio", "CAT-ELEC-03-01", 2699.00, 1750.00, "Bosch"),
        ("Cocina Semi-Industrial 5 Quemadores Triple Llama", "CAT-ELEC-03-01", 4199.00, 2700.00, "Dako"),
        ("Cocina a Gas Electrolux 4 Quemadores Horno Grill", "CAT-ELEC-03-01", 2399.00, 1550.00, "Electrolux"),
        ("Horno Empotrable Eléctrico Convección Bosch 66L", "CAT-ELEC-03-02", 3899.00, 2500.00, "Bosch"),
        ("Horno Empotrable a Gas Whirlpool 73L Grill", "CAT-ELEC-03-02", 3499.00, 2250.00, "Whirlpool"),
        ("Encimera de Inducción Bosch 4 Zonas TouchControl", "CAT-ELEC-03-02", 3299.00, 2100.00, "Bosch"),
        ("Encimera Vitrocerámica a Gas 5 Hornillas Midea", "CAT-ELEC-03-02", 2199.00, 1400.00, "Midea"),
        ("Microondas Digital Samsung 32L Espejo Cerámica", "CAT-ELEC-03-03", 1199.00, 780.00, "Samsung"),
        ("Microondas con Grill Whirlpool 25L Plata", "CAT-ELEC-03-03", 999.00, 650.00, "Whirlpool"),
        ("Microondas Compacto Oster 20L Blanco Giratorio", "CAT-ELEC-03-03", 649.00, 420.00, "Oster"),
        ("Microondas Digital 20L Botón Rápido", "CAT-ELEC-03-03", 580.00, 380.00, "Daewoo"), # Problemático 1

        # Climatización y Ventilación
        ("Aire Acondicionado Split Inverter Samsung 18000 BTU", "CAT-ELEC-04-01", 4399.00, 2850.00, "Samsung"),
        ("Aire Acondicionado Split Midea 12000 BTU Frío/Calor", "CAT-ELEC-04-01", 2699.00, 1750.00, "Midea"),
        ("Aire Acondicionado Split LG Dual Inverter 24000 BTU", "CAT-ELEC-04-01", 5499.00, 3600.00, "LG"),
        ("Aire Acondicionado Portátil 12000 BTU con Ruedas", "CAT-ELEC-04-01", 2899.00, 1900.00, "Midea"),
        ("Calefactor Cerámico Torre Oscilante 2000W Control", "CAT-ELEC-04-02", 549.00, 350.00, "Oster"),
        ("Calefactor Halógeno 3 Tubos Seguridad Antivuelco", "CAT-ELEC-04-02", 249.00, 160.00, "Midea"),
        ("Calefactor Cerámico Portátil 1500W Termostato", "CAT-ELEC-04-02", 320.00, 210.00, "Imaco"), # Problemático 2
        ("Ventilador de Torre Silencioso 3 Velocidades Timer", "CAT-ELEC-04-03", 429.00, 270.00, "Midea"),
        ("Ventilador de Pedestal Industrial 20 Pulgadas 130W", "CAT-ELEC-04-03", 389.00, 240.00, "Samurai"),
        ("Ventilador de Mesa Silencioso 16 Pulgadas", "CAT-ELEC-04-03", 199.00, 125.00, "Oster"),

        # Pequeños Electrodomésticos
        ("Freidora de Aire Digital Philips XL 6.2L Airfryer", "CAT-ELEC-05-01", 1299.00, 820.00, "Philips"),
        ("Freidora de Aire Doble Cesta Ninja DualZone 8L", "CAT-ELEC-05-01", 1799.00, 1150.00, "Ninja"),
        ("Freidora de Aire Manual Oster 3.2L Antiadherente", "CAT-ELEC-05-01", 599.00, 380.00, "Oster"),
        ("Freidora de Aire Compacta Midea 4L Táctil", "CAT-ELEC-05-01", 699.00, 440.00, "Midea"),
        ("Licuadora Reversible Osterizer 600W Vaso Boroclass", "CAT-ELEC-05-02", 549.00, 340.00, "Oster"),
        ("Licuadora de Alta Potencia Ninja Pro 1100W", "CAT-ELEC-05-02", 1149.00, 720.00, "Ninja"),
        ("Licuadora Turbo 800W Jarra Vidrio Desmontable", "CAT-ELEC-05-02", 340.00, 220.00, "Liliana"), # Problemático 3
        ("Procesador de Alimentos Cuisinart 8 Tazas Cuchilla Inox", "CAT-ELEC-05-02", 849.00, 540.00, "Cuisinart"),
        ("Mixer Batidora de Inmersión Braun Multiquick 7", "CAT-ELEC-05-02", 699.00, 440.00, "Braun"),
        ("Cafetera Expreso Oster Prima Latte II Bomba 19 Bar", "CAT-ELEC-05-03", 1699.00, 1080.00, "Oster"),
        ("Cafetera de Filtro Programable Black+Decker 12 Tazas", "CAT-ELEC-05-03", 329.00, 205.00, "Black+Decker"),
        ("Tetera Eléctrica Hervidora Inox Philips 1.7L", "CAT-ELEC-05-03", 229.00, 145.00, "Philips"),
        ("Batidora Planetaria KitchenAid Artisan 4.8L Roja", "CAT-ELEC-05-03", 3899.00, 2500.00, "KitchenAid"),
        ("Tostadora de Pan 2 Ranuras Anchas Oster Acero", "CAT-ELEC-05-03", 249.00, 155.00, "Oster"),
        ("Sandwichera Grill Panini Thomas Antiadherente", "CAT-ELEC-05-03", 279.00, 175.00, "Thomas"),

        # Televisores y Entretenimiento
        ("Smart TV Samsung 65 Pulgadas Crystal 4K UHD HDR", "CAT-ELEC-06-01", 4999.00, 3200.00, "Samsung"),
        ("Smart TV LG OLED 55 Pulgadas 4K Cinema 120Hz", "CAT-ELEC-06-01", 7999.00, 5200.00, "LG"),
        ("Smart TV TCL 50 Pulgadas QLED Google TV Dolby Vision", "CAT-ELEC-06-01", 3199.00, 2050.00, "TCL"),
        ("Smart TV Samsung 43 Pulgadas FHD Tizen Smart Hub", "CAT-ELEC-06-01", 2499.00, 1600.00, "Samsung"),
        ("Smart TV Sony Bravia 75 Pulgadas XR 4K HDR", "CAT-ELEC-06-01", 11999.00, 7800.00, "Sony"),
        ("Barra de Sonido Samsung 3.1 Canales con Subwoofer 300W", "CAT-ELEC-06-02", 1499.00, 950.00, "Samsung"),
        ("Barra de Sonido JBL Bar 2.0 Todo en Uno Bluetooth", "CAT-ELEC-06-02", 899.00, 580.00, "JBL"),
        ("Torre de Sonido Fiesta Sony MHC-V43D Luces Graves", "CAT-ELEC-06-02", 2799.00, 1800.00, "Sony"),
        ("Parlante Portátil Bluetooth JBL Charge 5 Impermeable", "CAT-ELEC-06-02", 999.00, 640.00, "JBL"),

        # Aspirado y Limpieza
        ("Aspiradora Robot Xiaomi Robot Vacuum Mapeo Láser", "CAT-ELEC-07-01", 2499.00, 1600.00, "Xiaomi"),
        ("Aspiradora Robot iRobot Roomba i3 Navegación WiFi", "CAT-ELEC-07-01", 3299.00, 2100.00, "iRobot"),
        ("Aspiradora Vertical Inalámbrica Philips SpeedPro 18V", "CAT-ELEC-07-01", 1399.00, 890.00, "Philips"),
        ("Aspiradora de Arrastre Kärcher VC3 Sin Bolsa 700W", "CAT-ELEC-07-01", 1199.00, 760.00, "Kärcher"),
        ("Hidrolavadora de Alta Presión Kärcher K2 Compact 110 Bar", "CAT-ELEC-07-01", 899.00, 580.00, "Kärcher"),
        ("Plancha a Vapor Vertical de Pie Oster Vapor Continuo", "CAT-ELEC-07-02", 699.00, 440.00, "Oster"),
        ("Plancha a Vapor Cerámica Philips Azur 2600W Antisarro", "CAT-ELEC-07-02", 449.00, 280.00, "Philips"),
        ("Plancha Tradicional Seca Black+Decker Pesada Suela Al", "CAT-ELEC-07-02", 189.00, 120.00, "Black+Decker"),

        # Cuidado Personal
        ("Secador de Cabello Profesional Babyliss Pro Iónico 2000W", "CAT-ELEC-08-01", 649.00, 410.00, "Babyliss"),
        ("Secador de Cabello Plegable Philips Essential 1200W", "CAT-ELEC-08-01", 199.00, 125.00, "Philips"),
        ("Plancha Alisadora de Cabello Remington Keratina y Aceite", "CAT-ELEC-08-01", 389.00, 240.00, "Remington"),
        ("Cepillo Secador Moldeador Revlon One-Step Voluminizador", "CAT-ELEC-08-01", 429.00, 270.00, "Revlon"),
        ("Afeitadora Eléctrica Rotativa Philips Serie 3000 Húmedo", "CAT-ELEC-08-02", 499.00, 310.00, "Philips"),
        ("Cortadora de Cabello y Barba Wahl Deluxe Kit 18 Piezas", "CAT-ELEC-08-02", 349.00, 220.00, "Wahl"),
        ("Trimmer Cortador de Nariz y Orejas Philips Serie 1000", "CAT-ELEC-08-02", 129.00, 80.00, "Philips"),
        ("Depiladora Eléctrica Braun Silk-Épil 5 Impermeable", "CAT-ELEC-08-02", 649.00, 410.00, "Braun"),

        # Catálogo complementario para alcanzar ~100 ítems
        ("Campana Extractora Decorativa Bosch 90cm Inox", "CAT-ELEC-03-02", 2199.00, 1400.00, "Bosch"),
        ("Dispensador de Agua Fría y Caliente Midea Gabinete", "CAT-ELEC-01-02", 999.00, 630.00, "Midea"),
        ("Cava de Vinos Eléctrica Mabe 12 Botellas Luz LED", "CAT-ELEC-01-02", 1899.00, 1200.00, "Mabe"),
        ("Olla Arrocera Multiusos Oster 1.8L Vaporera", "CAT-ELEC-05-03", 299.00, 185.00, "Oster"),
        ("Olla a Presión Eléctrica Multifunción Ninja 6L", "CAT-ELEC-05-03", 1199.00, 750.00, "Ninja"),
        ("Parrilla Eléctrica de Mesa George Foreman Antiadherente", "CAT-ELEC-05-03", 449.00, 280.00, "George Foreman"),
        ("Extractor de Jugos Nutribullet Pro 900W 2 Vasos", "CAT-ELEC-05-02", 849.00, 530.00, "Nutribullet"),
        ("Extractor Centrífugo de Verduras Philips 500W", "CAT-ELEC-05-02", 699.00, 440.00, "Philips"),
        ("Waflera Belga Giratoria Oster Placas Antiadherentes", "CAT-ELEC-05-03", 349.00, 215.00, "Oster"),
        ("Máquina para Hacer Hielo Portátil 12kg/día", "CAT-ELEC-01-02", 1299.00, 820.00, "Midea"),
        ("Purificador de Aire Xiaomi Smart Air Purifier 4 HEPA", "CAT-ELEC-04-03", 1499.00, 950.00, "Xiaomi"),
        ("Deshumedecedor de Ambiente Electrolux 20L Timer", "CAT-ELEC-04-03", 1799.00, 1150.00, "Electrolux"),
        ("Calefón a Gas Instantáneo Bosch 10L Tiro Natural", "CAT-ELEC-04-02", 1599.00, 1020.00, "Bosch"),
        ("Calefón Eléctrico Lorenzetti Blindado Ducha", "CAT-ELEC-04-02", 289.00, 180.00, "Lorenzetti"),
        ("Proyector Portátil Smart Samsung The Freestyle 100\"", "CAT-ELEC-06-01", 4499.00, 2900.00, "Samsung"),
        ("Soporte Articulado Móvil para TV 32 a 70 Pulgadas", "CAT-ELEC-06-02", 249.00, 140.00, "North Bayou"),
        ("Control Remoto Magic LG con Puntero Inalámbrico", "CAT-ELEC-06-02", 189.00, 110.00, "LG"),
        ("Cable HDMI 2.1 Ultra Alta Velocidad 8K 3 Metros", "CAT-ELEC-06-02", 129.00, 65.00, "Ugreen"),
        ("Lavavajillas Empotrable Bosch 13 Cubiertos SilencePlus", "CAT-ELEC-02-01", 5299.00, 3400.00, "Bosch"),
        ("Plancha de Cabello Remington Shine Therapy Aguacate", "CAT-ELEC-08-01", 349.00, 215.00, "Remington"),
    ]
    for idx, (nom, cat, pre, cos, mar) in enumerate(raw, 1):
        items.append({
            "idx": idx,
            "ref": f"PROD-ELEC-{idx:03d}",
            "name": nom,
            "cat_ref": cat,
            "sku": f"SKU-ELEC-{idx:03d}",
            "price": pre,
            "cost": cos,
            "brand": mar,
            "desc": f"{nom} con garantía oficial de fábrica 1 año. Marca {mar}."
        })
    return items


def build_products_ropa():
    items = []
    raw = [
        # Moda Hombre
        ("Camisa Oxford Cuello Botón Hombre Celeste", "CAT-ROPA-01-01", 249.00, 110.00, "Levi's"),
        ("Camisa Lino Manga Larga Hombre Blanca", "CAT-ROPA-01-01", 289.00, 130.00, "Zara"),
        ("Camisa Slim Fit Seda Satinada Talla S", "CAT-ROPA-01-01", 199.00, 95.00, "H&M"), # Problemático 1
        ("Polo Clásico Piqué Algodón Pima Azul Marino", "CAT-ROPA-01-01", 179.00, 80.00, "Tommy Hilfiger"),
        ("Polera Básica Cuello Redondo Pack x3 Algodón", "CAT-ROPA-01-01", 149.00, 65.00, "Pull&Bear"),
        ("Jeans Hombre 501 Original Fit Azul Stonewash", "CAT-ROPA-01-02", 449.00, 210.00, "Levi's"),
        ("Jeans Slim Tapered Hombre Negro Grafito", "CAT-ROPA-01-02", 349.00, 160.00, "Zara"),
        ("Pantalón Chino Casual Algodón Stretch Beige", "CAT-ROPA-01-02", 279.00, 125.00, "Mango Man"),
        ("Pantalón Cargo Urbano Multibolsillos Verde Militar", "CAT-ROPA-01-02", 299.00, 135.00, "Pull&Bear"),
        ("Blazer Casual Estructurado Lino Mezcla Gris", "CAT-ROPA-01-03", 589.00, 270.00, "Zara"),
        ("Chaqueta Bomber Aviador Cuero Sintético Café", "CAT-ROPA-01-03", 429.00, 195.00, "H&M"),
        ("Casaca Denim Jean con Forro de Corderito", "CAT-ROPA-01-03", 499.00, 230.00, "Levi's"),

        # Moda Mujer
        ("Blusa Fluida Cuello V Detalle Encaje Blanca", "CAT-ROPA-02-01", 189.00, 85.00, "Mango"),
        ("Camisa Satinada Botones Joya Verde Esmeralda", "CAT-ROPA-02-01", 229.00, 105.00, "Zara"),
        ("Top Asimétrico Canalé Manga Corta Negro", "CAT-ROPA-02-01", 129.00, 55.00, "Stradivarius"),
        ("Blusa Estampada Flores Gasa Escote Cruzado", "CAT-ROPA-02-01", 199.00, 90.00, "Mango"),
        ("Jeans Wide Leg Tiro Alto Celeste Claro", "CAT-ROPA-02-02", 329.00, 150.00, "Zara"),
        ("Jeans Skinny Push Up Mezclilla Azul Profundo", "CAT-ROPA-02-02", 299.00, 135.00, "Stradivarius"),
        ("Pantalón Palazzo Cintura Alta Lino Terracota", "CAT-ROPA-02-02", 269.00, 120.00, "Mango"),
        ("Pantalón de Vestir Recto con Pinzas Negro", "CAT-ROPA-02-02", 249.00, 110.00, "Zara"),
        ("Falda Midi Plisada Cintura Elástica Champagne", "CAT-ROPA-02-03", 219.00, 98.00, "Zara"),
        ("Minifalda Denim con Botones Frontales", "CAT-ROPA-02-03", 179.00, 80.00, "Pull&Bear"),
        ("Shorts de Lino con Cinturón Moño Arena", "CAT-ROPA-02-03", 159.00, 70.00, "Mango"),

        # Vestidos y Trajes
        ("Vestido Midi Cruzado Estampado Floral", "CAT-ROPA-03-01", 289.00, 130.00, "Mango"),
        ("Vestido Camisero Algodón Rayas con Lazo", "CAT-ROPA-03-01", 259.00, 115.00, "Zara"),
        ("Vestido Fiesta Satén Escote V Espalda Descubierta", "CAT-ROPA-03-02", 449.00, 210.00, "Zara"), # Problemático 2
        ("Vestido Largo Gala con Abertura Lateral Rojo", "CAT-ROPA-03-02", 599.00, 280.00, "Mango"),
        ("Vestido Cóctel Tubo Encaje Negro Sofisticado", "CAT-ROPA-03-02", 389.00, 180.00, "H&M"),
        ("Traje Sastre Femenino Blazer y Pantalón Camel", "CAT-ROPA-03-03", 699.00, 320.00, "Zara"),
        ("Terno Ejecutivo Masculino 2 Piezas Slim Azul Noche", "CAT-ROPA-03-03", 899.00, 420.00, "Mango Man"),

        # Ropa Deportiva
        ("Polera Deportiva Dry-Fit Nike Pro Transpirable", "CAT-ROPA-04-01", 199.00, 95.00, "Nike"),
        ("Polera Entrenamiento Adidas Aeroready Clásica", "CAT-ROPA-04-01", 189.00, 90.00, "Adidas"),
        ("Top Deportivo Sujeción Alta Under Armour", "CAT-ROPA-04-01", 219.00, 105.00, "Under Armour"),
        ("Calzas Deportivas Tiro Alto Moldeadoras Nike One", "CAT-ROPA-04-02", 299.00, 140.00, "Nike"),
        ("Leggings Deportivos Adidas 3 Franjas Compresión", "CAT-ROPA-04-02", 279.00, 130.00, "Adidas"),
        ("Shorts Running Hombre 2 en 1 con Malla Interna", "CAT-ROPA-04-02", 179.00, 80.00, "Nike"),
        ("Buzo Completo Deportivo Jacket y Jogger Adidas", "CAT-ROPA-04-03", 549.00, 260.00, "Adidas"),
        ("Cortavientos Liviano Impermeable Running Puma", "CAT-ROPA-04-03", 349.00, 160.00, "Puma"),
        ("Polerón con Capucha Hoodie Nike Club Fleece", "CAT-ROPA-04-03", 399.00, 190.00, "Nike"),

        # Abrigos y Ropa de Invierno
        ("Chompa de Alpaca Fina Cuello Tortuga Hueso", "CAT-ROPA-05-01", 389.00, 180.00, "Artesanía Andina"),
        ("Suéter Tejido Trenzado Oversize Lana Suave", "CAT-ROPA-05-01", 279.00, 125.00, "H&M"),
        ("Cardigan Largo Botones Carey Algodón Gris", "CAT-ROPA-05-01", 239.00, 110.00, "Zara"),
        ("Casaca Acolchada Plumas Ultraligera Compactable", "CAT-ROPA-05-02", 499.00, 230.00, "Columbia"),
        ("Parka Larga con Capucha Pelo Sintético Verde", "CAT-ROPA-05-02", 589.00, 275.00, "Zara"),
        ("Casaca Biker Cuero Sintético Cierres Metálicos", "CAT-ROPA-05-02", 399.00, 190.00, "Pull&Bear"), # Problemático 3
        ("Abrigo Largo Paño Mezcla Lana Cuello Solapa Negro", "CAT-ROPA-05-03", 699.00, 330.00, "Mango"),
        ("Gabardina Trench Clásica Doble Botonadura Beige", "CAT-ROPA-05-03", 649.00, 305.00, "Zara"),

        # Ropa Infantil
        ("Pack x5 Bodies Algodón Pima Bebé Unisex", "CAT-ROPA-06-01", 169.00, 75.00, "Carter's"),
        ("Enterizo Térmico Polar con Pies Estampado Osito", "CAT-ROPA-06-01", 139.00, 60.00, "Carter's"),
        ("Jardinera Denim Niños con Camiseta Rayada", "CAT-ROPA-06-02", 219.00, 100.00, "OshKosh"),
        ("Vestido Niña Tul Fiesta con Moño Rosa Pastel", "CAT-ROPA-06-02", 199.00, 90.00, "H&M Kids"),
        ("Conjunto Deportivo Niño Sudadera y Jogger Puma", "CAT-ROPA-06-02", 279.00, 130.00, "Puma Kids"),
        ("Pantalón Jean Niña Cintura Ajustable Elástica", "CAT-ROPA-06-02", 159.00, 70.00, "Zara Kids"),

        # Ropa Interior y Pijamas
        ("Pijama 2 Piezas Algodón Camisera Rayas Azul", "CAT-ROPA-07-01", 199.00, 88.00, "Women'secret"),
        ("Pijama Satén Seda Top Tirantes y Short Femenino", "CAT-ROPA-07-01", 169.00, 75.00, "Oysho"),
        ("Pijama Hombre Franela Cuadros Pantalón y Polo", "CAT-ROPA-07-01", 219.00, 98.00, "Calvin Klein"),
        ("Pack x3 Bóxers Algodón Stretch Elástico Logotipo", "CAT-ROPA-07-02", 149.00, 65.00, "Calvin Klein"),
        ("Brasier Push Up Copas Moldeadas Encaje Suave", "CAT-ROPA-07-02", 139.00, 60.00, "Women'secret"),
        ("Pack x6 Calcetines Invisibles Deportivos Algodón", "CAT-ROPA-07-02", 69.00, 28.00, "Nike"),

        # Accesorios
        ("Cinturón Reversible Cuero Genuino Hebilla Mate", "CAT-ROPA-08-01", 159.00, 70.00, "Tommy Hilfiger"),
        ("Cinturón Femenino Cuero Hebilla Redonda Dorada", "CAT-ROPA-08-01", 129.00, 55.00, "Zara"),
        ("Billetera Cuero Triple Pliegue con Protección RFID", "CAT-ROPA-08-01", 189.00, 80.00, "Fossil"),
        ("Bufanda Tejida Lana Jacquard Flecos Camel", "CAT-ROPA-08-02", 119.00, 50.00, "Zara"),
        ("Gorra Clásica Beisbolera Bordada Logotipo", "CAT-ROPA-08-02", 149.00, 65.00, "New Era"),
        ("Gorra Pescador Bucket Hat Algodón Negro", "CAT-ROPA-08-02", 99.00, 42.00, "Pull&Bear"),

        # Complementos para completar ~100 productos
        ("Chaleco Acolchado Repelente al Agua Hombre", "CAT-ROPA-01-03", 329.00, 150.00, "Columbia"),
        ("Bermuda Casual Gabardina Bolsillos Laterales", "CAT-ROPA-01-02", 189.00, 85.00, "Zara"),
        ("Polera Cuello Tortuga Algodón Manga Larga", "CAT-ROPA-01-01", 159.00, 70.00, "H&M"),
        ("Kimono Estampado Bohemio Flecos Verano", "CAT-ROPA-02-01", 179.00, 80.00, "Mango"),
        ("Jumpsuit Enterizo Lino con Cinturón Verde Salvia", "CAT-ROPA-02-02", 349.00, 160.00, "Zara"),
        ("Blazer Cruzado Botones Metálicos Mujer Marino", "CAT-ROPA-02-01", 499.00, 230.00, "Mango"),
        ("Falda Tubo Cuero Sintético Abertura Trasera", "CAT-ROPA-02-03", 229.00, 105.00, "Stradivarius"),
        ("Vestido Camisero Cuadros Vichy Cinturón Lazo", "CAT-ROPA-03-01", 249.00, 110.00, "Pull&Bear"),
        ("Faja Modeladora Reductora Invisible Sin Costuras", "CAT-ROPA-07-02", 189.00, 80.00, "Leonisa"),
        ("Guantes Térmicos Dedo Táctil Smartphone", "CAT-ROPA-08-02", 79.00, 32.00, "The North Face"),
        ("Sombrero de Paja Fedora Ala Ancha Cinta Negra", "CAT-ROPA-08-02", 149.00, 65.00, "Zara"),
        ("Poncho Andino Geométrico Flecos Lana Suave", "CAT-ROPA-05-01", 319.00, 140.00, "Artesanía Andina"),
        ("Polerón Canguro Unisex Algodón Peinado Gris", "CAT-ROPA-04-03", 269.00, 120.00, "Champion"),
        ("Jogger Pants Algodón Puños Elásticos Urbano", "CAT-ROPA-04-02", 219.00, 95.00, "Pull&Bear"),
        ("Polo Piqué Mujer Corte Silueta Blanco", "CAT-ROPA-02-01", 169.00, 75.00, "Lacoste"),
        ("Camisa Jeans Denim Claro Lavado Desgastado", "CAT-ROPA-01-01", 279.00, 125.00, "Levi's"),
        ("Chaleco Tejido Escote V Lana Estilo Preppy", "CAT-ROPA-01-03", 199.00, 90.00, "Zara"),
        ("Shorts Deportivos Femeninos Pretina Ancha", "CAT-ROPA-04-02", 139.00, 60.00, "Nike"),
        ("Bata de Baño Afelpada Algodón 100% Blanca", "CAT-ROPA-07-01", 289.00, 130.00, "Cannon"),
        ("Bañador Enterizo Reductor Tirantes Ajustables", "CAT-ROPA-02-01", 249.00, 110.00, "Speedo"),
        ("Camiseta Térmica Manga Larga Cuello Redondo", "CAT-ROPA-04-01", 149.00, 65.00, "Under Armour"),
        ("Jeans Regular Fit Lavado Oscuro Wrangler", "CAT-ROPA-01-02", 369.00, 170.00, "Wrangler"),
        ("Polera Gráfica Urbana Algodón Oversize", "CAT-ROPA-01-01", 169.00, 75.00, "Pull&Bear"),
        ("Falda Pantalón Lino Cruzada Estilo Skort", "CAT-ROPA-02-03", 199.00, 88.00, "Zara"),
        ("Enterizo Palazzo Manga Larga Fiesta Satén", "CAT-ROPA-03-02", 429.00, 195.00, "Mango"),
        ("Casaca Cortavientos Empacable Running Nike", "CAT-ROPA-04-03", 359.00, 165.00, "Nike"),
        ("Chompa Cuello V Lana Merino Suave", "CAT-ROPA-05-01", 319.00, 145.00, "H&M"),
        ("Vestido Midi Camisero Estampado Lunares", "CAT-ROPA-03-01", 279.00, 125.00, "Zara"),
        ("Bóxers Microfibra Deportivos Pack x3", "CAT-ROPA-07-02", 139.00, 60.00, "Calvin Klein"),
        ("Chaleco Sastre Mujer Lino Botones Tortoise", "CAT-ROPA-02-01", 289.00, 130.00, "Mango"),
        ("Blusa Camisera Manga Globo Algodón Blanco", "CAT-ROPA-02-01", 219.00, 95.00, "Stradivarius"),
        ("Bermuda Jogger Algodón Rústico Verano", "CAT-ROPA-01-02", 179.00, 80.00, "H&M"),
        ("Pijama Térmica Micropolar Estampada", "CAT-ROPA-07-01", 189.00, 85.00, "Women'secret"),
        ("Pañuelo de Seda Estampado Floral Cuello", "CAT-ROPA-08-02", 109.00, 45.00, "Mango"),
        ("Bufanda Infinita Tejida Trenzas Invierno", "CAT-ROPA-08-02", 129.00, 55.00, "Zara"),
    ]
    for idx, (nom, cat, pre, cos, mar) in enumerate(raw, 1):
        items.append({
            "idx": idx,
            "ref": f"PROD-ROPA-{idx:03d}",
            "name": nom,
            "cat_ref": cat,
            "sku": f"SKU-ROPA-{idx:03d}",
            "price": pre,
            "cost": cos,
            "brand": mar,
            "desc": f"{nom}. Colección de temporada confeccionada con estándares de calidad de {mar}."
        })
    return items


def build_products_zapatos():
    items = []
    raw = [
        # Calzado Deportivo y Running
        ("Zapatillas Running Nike Air Zoom Pegasus 40", "CAT-ZAP-01-01", 799.00, 420.00, "Nike"),
        ("Zapatillas Running Adidas Ultraboost Light 23", "CAT-ZAP-01-01", 999.00, 520.00, "Adidas"),
        ("Zapatillas Trail Running Asics Gel-Venture 9", "CAT-ZAP-01-01", 589.00, 310.00, "Asics"),
        ("Zapatillas Running Under Armour Charged Assert 9", "CAT-ZAP-01-01", 499.00, 260.00, "Under Armour"),
        ("Zapatillas Training Puma Fuse 2.0 Suela Plana", "CAT-ZAP-01-02", 529.00, 275.00, "Puma"),
        ("Zapatillas Crossfit Reebok Nano X3 Soporte", "CAT-ZAP-01-02", 749.00, 390.00, "Reebok"),
        ("Zapatillas Básquetbol Nike Precision 6 Caña Media", "CAT-ZAP-01-03", 569.00, 295.00, "Nike"),
        ("Chuteras Fútbol Campo Adidas Predator Accuracy", "CAT-ZAP-01-03", 699.00, 360.00, "Adidas"),
        ("Zapatillas Futsal Nike Tiempo Legend Suela Goma", "CAT-ZAP-01-03", 449.00, 230.00, "Nike"),

        # Calzado Formal Hombre
        ("Zapatos Oxford Cuero Genuino Suela Baqueta Café", "CAT-ZAP-02-01", 649.00, 320.00, "Clarks"),
        ("Zapatos Oxford Negros Charol Puntera Lisa Traje", "CAT-ZAP-02-01", 589.00, 290.00, "Florsheim"),
        ("Mocasines de Cuero Vacuno Penny Loafer Coñac", "CAT-ZAP-02-02", 529.00, 260.00, "Hush Puppies"),
        ("Mocasines Náuticos Cuero Graso Cordón Cuero", "CAT-ZAP-02-02", 489.00, 240.00, "Timberland"),
        ("Zapatos Derby Clásicos Antideslizantes Marrón", "CAT-ZAP-02-03", 549.00, 270.00, "Clarks"),
        ("Zapatos Doble Hebilla Monkstrap Burdeos Cuero", "CAT-ZAP-02-03", 699.00, 350.00, "Cardinale"),
        ("Zapatos Oxford Suela Rígida Sin Amortiguación", "CAT-ZAP-02-01", 380.00, 190.00, "ClassicMen"), # Problemático 1

        # Calzado Formal y Fiesta Mujer
        ("Tacones Stiletto Charol 10cm Punta Fina Rojo", "CAT-ZAP-03-01", 399.00, 185.00, "Vizzano"), # Problemático 2
        ("Stilettos Cuero Nude Tacón Aguja 8cm Elegantes", "CAT-ZAP-03-01", 449.00, 215.00, "Schutz"),
        ("Pumps Negros Clásicos Tacón Bloque 6cm Cómodos", "CAT-ZAP-03-02", 349.00, 165.00, "Piccadilly"),
        ("Zapatos Salón Cuero Suave Plantilla Gel Plantar", "CAT-ZAP-03-02", 389.00, 185.00, "Hush Puppies"),
        ("Sandalias Tacón Fiesta Tiras Cruzadas Glitter Dorado", "CAT-ZAP-03-03", 329.00, 155.00, "Moleca"),
        ("Sandalias Pulsera Tobillo Tacón Ancho Plata", "CAT-ZAP-03-03", 299.00, 140.00, "Vizzano"),

        # Casual y Sneakers
        ("Sneakers Urbanos Blancos Cuero Nike Court Vision", "CAT-ZAP-04-01", 499.00, 260.00, "Nike"),
        ("Zapatillas Urbanas Adidas Grand Court 2.0 Clásicas", "CAT-ZAP-04-01", 459.00, 235.00, "Adidas"),
        ("Zapatillas Lona Caña Baja Converse Chuck Taylor All Star", "CAT-ZAP-04-01", 399.00, 200.00, "Converse"),
        ("Zapatillas Skate Vans Old Skool Raya Lateral", "CAT-ZAP-04-01", 489.00, 250.00, "Vans"),
        ("Zapatillas Slip-On Elásticas Skechers Go Walk 6", "CAT-ZAP-04-02", 429.00, 215.00, "Skechers"),
        ("Zapatillas Ligeras Transpirables de Verano Puma", "CAT-ZAP-04-02", 369.00, 185.00, "Puma"),
        ("Alpargatas Cómodas Suela Yute Cosidas a Mano", "CAT-ZAP-04-03", 189.00, 85.00, "Toms"),
        ("Mocasines Casuales Lona Suave Sin Cordones", "CAT-ZAP-04-03", 249.00, 115.00, "Hush Puppies"),

        # Botas y Botines
        ("Botines Chelsea Cuero Gamuza Hombre Café", "CAT-ZAP-05-01", 629.00, 310.00, "Clarks"),
        ("Botines de Cuero Tacón Medio Femeninos Negro", "CAT-ZAP-05-01", 489.00, 240.00, "Piccadilly"),
        ("Botas Clásicas Amarillas Timberland Premium 6 Pulgadas", "CAT-ZAP-05-02", 1199.00, 620.00, "Timberland"),
        ("Botas Montañeras Waterproof Suela Vibram Columbia", "CAT-ZAP-05-02", 899.00, 460.00, "Columbia"),
        ("Botas Montañeras Alta Montaña Rígidas Impermeables", "CAT-ZAP-05-02", 550.00, 275.00, "TrekMaster"), # Problemático 3
        ("Botas Altas de Cuero Hasta la Rodilla Elástico", "CAT-ZAP-05-03", 799.00, 390.00, "Vizzano"),
        ("Botines Estilo Militar Acordonados con Cierre", "CAT-ZAP-05-03", 449.00, 215.00, "Pull&Bear"),

        # Sandalias y Verano
        ("Sandalias Planas Anatómicas de Corcho Birkenstock Arizona", "CAT-ZAP-06-01", 599.00, 310.00, "Birkenstock"),
        ("Sandalias Cuero Hombre Doble Correa Hebilla", "CAT-ZAP-06-01", 289.00, 135.00, "Hush Puppies"),
        ("Sandalias Femeninas Plataforma Yute Trenzado", "CAT-ZAP-06-02", 279.00, 130.00, "Moleca"),
        ("Sandalias Cuña Corcho Suave Tiras Metalizadas", "CAT-ZAP-06-02", 249.00, 115.00, "Vizzano"),
        ("Chancletas Havainas Clásicas Tiras de Goma", "CAT-ZAP-06-03", 99.00, 42.00, "Havaianas"),
        ("Sandalias Slide Deportivas Nike Victori One", "CAT-ZAP-06-03", 199.00, 95.00, "Nike"),
        ("Sandalias Slide Adidas Adilette Comfort Suave", "CAT-ZAP-06-03", 219.00, 105.00, "Adidas"),

        # Infantil y Escolar
        ("Zapatos Escolares Cuero Negro Niño Puntera Reforzada", "CAT-ZAP-07-01", 249.00, 115.00, "Colloky"),
        ("Zapatos Escolares Merlina Guillermina Niña Cuero", "CAT-ZAP-07-01", 239.00, 110.00, "Bubble Gummers"),
        ("Zapatillas Luces LED Recargables Infantil Skechers", "CAT-ZAP-07-02", 349.00, 165.00, "Skechers Kids"),
        ("Zapatillas Blancas Velcro Deportivo Escolar", "CAT-ZAP-07-02", 199.00, 90.00, "Puma Kids"),
        ("Botas de Lluvia Infantil de Goma Impermeable", "CAT-ZAP-07-02", 149.00, 65.00, "Bubble Gummers"),

        # Calzado de Seguridad y Trabajo
        ("Botas de Seguridad Puntera de Acero CAT Holton", "CAT-ZAP-08-01", 899.00, 460.00, "CAT"),
        ("Botas de Trabajo Cuero Graso Suela Antideslizante", "CAT-ZAP-08-01", 649.00, 320.00, "Timberland PRO"),
        ("Zapatos Industriales Dieléctricos Livianos Kevlar", "CAT-ZAP-08-02", 589.00, 290.00, "Dickies"),
        ("Botas Blancas Sanitarias PVC Caña Media Frigorífico", "CAT-ZAP-08-02", 189.00, 85.00, "Segurmax"),

        # Complementos para completar ~100 productos
        ("Zapatillas Retro Running New Balance 574 Clásicas", "CAT-ZAP-01-01", 689.00, 350.00, "New Balance"),
        ("Zapatillas Básquetbol Jordan Stay Loyal Cuero", "CAT-ZAP-01-03", 899.00, 470.00, "Nike Jordan"),
        ("Zapatillas Deportivas Suela Espuma Ligera Fila", "CAT-ZAP-01-02", 329.00, 155.00, "Fila"),
        ("Zapatos Náuticos Gamuza Suela Caucho Blanco", "CAT-ZAP-02-02", 429.00, 205.00, "Sperry"),
        ("Mocasines Cuero Gamuzado Antifaz Hombre Miel", "CAT-ZAP-02-02", 469.00, 225.00, "Florsheim"),
        ("Zapatos Charol Fiesta Mujer Tacón Medio Ancho", "CAT-ZAP-03-02", 319.00, 145.00, "Modare"),
        ("Botines Tacón Fino Punta Afilada Cuero Marfil", "CAT-ZAP-05-01", 499.00, 235.00, "Zara"),
        ("Botas de Montaña Ligeras Quechua Impermeables", "CAT-ZAP-05-02", 429.00, 205.00, "Quechua"),
        ("Zapatillas Running Asfalto Saucony Cohesion 16", "CAT-ZAP-01-01", 549.00, 275.00, "Saucony"),
        ("Zapatos Confort Plantilla Ortopédica Cuero Señora", "CAT-ZAP-03-02", 359.00, 165.00, "Piccadilly"),
        ("Zapatillas Tenis Polvo de Ladrillo Asics Gel-Game", "CAT-ZAP-01-02", 629.00, 315.00, "Asics"),
        ("Zapatos Derby Casuales Suela EVA Ultraliviana", "CAT-ZAP-02-03", 449.00, 215.00, "Hush Puppies"),
        ("Sandalias Cuero gladiador Tiras al Tobillo", "CAT-ZAP-06-01", 249.00, 115.00, "Moleca"),
        ("Sneakers Plataforma Mujer Estilo Retro Chunky", "CAT-ZAP-04-01", 389.00, 185.00, "Fila"),
        ("Zapatos Borceguíes de Cuero Tácticos Policiales", "CAT-ZAP-08-01", 529.00, 260.00, "Magnum"),
        ("Zapatillas Padel Suela Espiga Bullpadel", "CAT-ZAP-01-02", 599.00, 305.00, "Bullpadel"),
        ("Pantuflas Forradas Corderito Suela Goma Casa", "CAT-ZAP-06-03", 129.00, 55.00, "Hush Puppies"),
        ("Calzador Metálico Mango Largo y Cepillo de Lustre", "CAT-ZAP-02-01", 69.00, 25.00, "Kiwi"),
        ("Plantillas Ortopédicas Gel Silicona Amortiguación", "CAT-ZAP-01-01", 89.00, 35.00, "Dr. Scholl's"),
        ("Impermeabilizante en Aerosol para Cuero y Gamuza", "CAT-ZAP-05-02", 79.00, 30.00, "Tarrago"),
        ("Zapatillas Trail Saucony Peregrine 13 Suela Agarre", "CAT-ZAP-01-01", 699.00, 350.00, "Saucony"),
        ("Botines Gamuza Mujer Tacón Cuadrado Vizzano Negro", "CAT-ZAP-05-01", 459.00, 220.00, "Vizzano"),
        ("Zapatos Monkstrap Cuero Graso Clarks Hebilla Doble", "CAT-ZAP-02-03", 649.00, 320.00, "Clarks"),
        ("Sandalias Romanas Cuero Genuino Hush Puppies Suave", "CAT-ZAP-06-01", 299.00, 140.00, "Hush Puppies"),
        ("Zapatillas Skate DC Shoes Pure Cuero y Nobuk", "CAT-ZAP-04-01", 469.00, 235.00, "DC Shoes"),
        ("Zapatillas Volley Asics Gel-Rocket 11 Cancha", "CAT-ZAP-01-02", 529.00, 265.00, "Asics"),
        ("Zapatos Oxford Puntera Picada Brogue Café Suela Cuero", "CAT-ZAP-02-01", 689.00, 340.00, "Florsheim"),
        ("Botas Chelsea Suela Chunky Track Pull&Bear Negro", "CAT-ZAP-05-01", 499.00, 240.00, "Pull&Bear"),
        ("Sandalias Plataforma Corcho Verano Piccadilly", "CAT-ZAP-06-02", 289.00, 135.00, "Piccadilly"),
        ("Zapatillas Urbanas Adidas Stan Smith Clásicas Blancas", "CAT-ZAP-04-01", 549.00, 280.00, "Adidas"),
        ("Mocasines Confort Plantilla Viscoelástica Piccadilly", "CAT-ZAP-03-02", 349.00, 160.00, "Piccadilly"),
        ("Zapatos Colegiales Piel Cordones Bata Resistente", "CAT-ZAP-07-01", 219.00, 95.00, "Bata"),
        ("Botas Seguridad Puntera Composite Dieléctricas", "CAT-ZAP-08-01", 699.00, 340.00, "Segurmax"),
        ("Zapatillas Balonmano Mizuno Wave Stealth Sala", "CAT-ZAP-01-02", 589.00, 290.00, "Mizuno"),
        ("Zapatillas Casuales New Balance 327 Retro Suela Tacos", "CAT-ZAP-04-01", 629.00, 315.00, "New Balance"),
        ("Zapatos Salón Charol Nude Tacón Aguja 7cm Schutz", "CAT-ZAP-03-01", 489.00, 235.00, "Schutz"),
        ("Sandalias Playeras Ipanema Anatómicas Brasil", "CAT-ZAP-06-03", 89.00, 38.00, "Ipanema"),
        ("Zapatos Derby Cuero Encerado Vintage Suela Tractor", "CAT-ZAP-02-03", 569.00, 275.00, "Cardinale"),
        ("Zapatillas Running Nike Revolution 6 Next Nature", "CAT-ZAP-01-01", 449.00, 220.00, "Nike"),
        ("Botines Chelsea Charol Elástico Lateral Vizzano", "CAT-ZAP-05-01", 419.00, 200.00, "Vizzano"),
        ("Zapatillas Tenis Asics Court Speed FF Todas Superficies", "CAT-ZAP-01-02", 599.00, 300.00, "Asics"),
        ("Sandalias Cuero Confort Plantilla Acolchada", "CAT-ZAP-06-01", 269.00, 125.00, "Piccadilly"),
        ("Zapatos Bailarina Piel Punta Redonda Moño Clásico", "CAT-ZAP-03-02", 279.00, 130.00, "Moleca"),
        ("Botas Senderismo Suela Agarre Trekking Quechua", "CAT-ZAP-05-02", 489.00, 235.00, "Quechua"),
        ("Spray Desodorante Antibacterial para Calzado", "CAT-ZAP-08-02", 59.00, 22.00, "Kiwi"),
    ]
    for idx, (nom, cat, pre, cos, mar) in enumerate(raw, 1):
        items.append({
            "idx": idx,
            "ref": f"PROD-ZAP-{idx:03d}",
            "name": nom,
            "cat_ref": cat,
            "sku": f"SKU-ZAP-{idx:03d}",
            "price": pre,
            "cost": cos,
            "brand": mar,
            "desc": f"{nom}. Calzado original con garantía de confort y durabilidad de {mar}."
        })
    return items


# ─────────────────────────────────────────────────────────────────────────────
# GENERADOR DE CLIENTES BOLIVIANOS ÚNICOS
# ─────────────────────────────────────────────────────────────────────────────

def generate_customers(store_data, count=350, start_id=1, email_domain_suffix=""):
    customers = []
    first_names = store_data["first_names"]
    last_names_1 = store_data["last_names_1"]
    last_names_2 = store_data["last_names_2"]
    cities = store_data["cities"]
    code = store_data["store_code"]

    used_emails = set()
    used_ci_nits = set()

    for i in range(count):
        cust_id = start_id + i
        fn = first_names[i % len(first_names)]
        ln1 = last_names_1[(i * 3) % len(last_names_1)]
        ln2 = last_names_2[(i * 7 + 1) % len(last_names_2)]
        full_name = f"{fn} {ln1} {ln2}"

        # Email único @example.com
        clean_fn = fn.lower().replace(" ", "").replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o").replace("ú", "u").replace("ñ", "n")
        clean_ln = ln1.lower().replace(" ", "").replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o").replace("ú", "u").replace("ñ", "n")
        email = f"{clean_fn}.{clean_ln}.{code.lower()}{cust_id:04d}@example.com"
        used_emails.add(email)

        # CI/NIT único boliviano
        # 80% CI (7 a 8 dígitos), 20% NIT (10 a 11 dígitos)
        if i % 5 == 0:
            ci_nit = f"102{code_to_num(code)}{cust_id:06d}01"
        else:
            ci_nit = f"{code_to_num(code)}{cust_id:05d}"
        used_ci_nits.add(ci_nit)

        phone_num = 70000000 + (code_to_num(code) * 100000) + cust_id
        phone = f"+591 {phone_num}"

        # Fecha de nacimiento realista (entre 1968 y 2004)
        birth_year = 1970 + (i % 34)
        birth_month = 1 + (i % 12)
        birth_day = 1 + ((i * 3) % 28)
        birth_date = f"{birth_year:04d}-{birth_month:02d}-{birth_day:02d}"

        city = cities[i % len(cities)]

        customers.append({
            "ref": f"CLI-{code}-{cust_id:04d}",
            "name": full_name,
            "ci_nit": ci_nit,
            "email": email,
            "phone": phone,
            "birth_date": birth_date,
            "city": city
        })

    return customers


def code_to_num(code):
    return sum(ord(c) for c in code) % 90 + 10


# ─────────────────────────────────────────────────────────────────────────────
# MOTOR GENERADOR DE VENTAS Y REEMBOLSOS (STORYTELLING DASHBOARD)
# ─────────────────────────────────────────────────────────────────────────────

def generate_sales_and_refunds(store_data, products, customers, sellers, total_sales=3500, total_refunds=200, base_date=None):
    """
    Genera ventas y reembolsos que 'cuentan una historia' para el dashboard:
    1. Distribución desigual de ventas (Top productos claros / Ley de Pareto).
    2. 10 a 15 productos con stock bajo (stock <= 5).
    3. 10 a 15 productos sin ventas en los últimos 30 días.
    4. Balance positivo en el mes actual y diferente al mes anterior.
    5. Crecimiento progresivo de ventas hacia los últimos meses.
    6. Mayor volumen en fines de semana (Sábados y Domingos).
    7. Reembolsos concentrados en 3 productos problemáticos definidos.
    """
    if base_date is None:
        base_date = datetime.datetime.now()

    code = store_data["store_code"]
    num_products = len(products)

    # 1. Identificar productos especiales
    # Productos Top (los primeros 8 productos)
    top_products = products[:8]

    # Productos problemáticos con alto reembolso (índices 10, 11, 12)
    problematic_products = [products[10], products[11], products[12]]
    problematic_refs = {p["ref"] for p in problematic_products}

    # Productos con stock bajo (índices 20 a 29 -> 10 productos)
    low_stock_indices = set(range(20, 30))

    # Productos sin ventas en los últimos 30 días (índices 40 a 52 -> 13 productos)
    stagnant_indices = set(range(40, 53))
    stagnant_refs = {products[i]["ref"] for i in stagnant_indices}

    # Asignar stocks iniciales en catálogo de productos
    for i, p in enumerate(products):
        if i in low_stock_indices:
            # Stock bajo entre 1 y 4 (menor o igual a stock_minimo = 5)
            p["stock"] = 1 + (i % 4)
        elif i in stagnant_indices:
            # Stock inmovilizado entre 20 y 60 unidades
            p["stock"] = 25 + (i * 3) % 40
        elif i < 8:
            # Productos top con alto stock para responder a demanda
            p["stock"] = 120 + (i * 15)
        else:
            p["stock"] = 30 + (i * 5) % 80

    # 2. Pesos de probabilidad de compra para los productos
    # Usamos distribución sesgada (Pareto)
    product_weights = []
    for i, p in enumerate(products):
        if i < 8:
            # Top sellers: peso muy alto
            weight = 45.0 / (i + 1) ** 0.6
        elif i in stagnant_indices:
            # Productos estancados: peso moderado (pero se filtrarán en los últimos 30 días)
            weight = 3.0
        elif p["ref"] in problematic_refs:
            # Problemáticos: peso suficiente para generar ventas y reembolsos
            weight = 8.0
        else:
            weight = 10.0 / (1 + (i % 25)) ** 0.5
        product_weights.append(weight)

    # 3. Modelado temporal de los últimos 6 meses (180 días)
    # Día 0 = base_date (hoy)
    # Día 180 = hace 6 meses
    days_weights = []
    for day_ago in range(181):
        # Tendencia de crecimiento hacia el presente: día 0 tiene ~3x probabilidad que día 180
        time_factor = 1.0 + 2.5 * ((180.0 - day_ago) / 180.0) ** 1.4

        sale_dt = base_date - datetime.timedelta(days=day_ago)
        weekday = sale_dt.weekday() # 0 = lunes, 5 = sábado, 6 = domingo

        # Ponderación de fin de semana (sábado y domingo ~1.8x, viernes ~1.3x)
        if weekday in (5, 6):
            dow_factor = 1.85
        elif weekday == 4:
            dow_factor = 1.30
        else:
            dow_factor = 0.90

        days_weights.append(time_factor * dow_factor)

    total_days_weight = sum(days_weights)
    days_prob = [w / total_days_weight for w in days_weights]

    # Vendedores ponderados
    seller_weights = [s["weight"] for s in sellers]

    sales_records = []
    details_records = []
    refund_candidates = [] # Ventas con productos problemáticos que serán reembolsadas

    det_counter = 1

    for vta_idx in range(1, total_sales + 1):
        vta_ref = f"VTA-{code}-{vta_idx:05d}"
        ped_num = f"PED-{code}-{vta_idx:05d}"

        # Elegir día hacia atrás
        day_ago = random.choices(range(181), weights=days_prob, k=1)[0]
        hour = random.choices(
            range(8, 23),
            weights=[1, 2, 4, 7, 10, 9, 8, 7, 8, 10, 9, 5, 2, 1, 1],
            k=1
        )[0]
        minute = random.randint(0, 59)
        second = random.randint(0, 59)
        sale_dt = base_date - datetime.timedelta(days=day_ago, hours=(23 - hour), minutes=minute, seconds=second)
        fecha_str = sale_dt.strftime("%Y-%m-%d %H:%M:%S")

        is_last_30_days = (day_ago <= 30)

        # Elegir cliente y vendedor
        customer = random.choice(customers)
        seller = random.choices(sellers, weights=seller_weights, k=1)[0]

        # Método de pago y canal
        metodo_pago = random.choices(METODOS_PAGO, weights=METODOS_PAGO_PESOS, k=1)[0]
        canal = random.choices(CANALES_ORIGEN, weights=CANALES_ORIGEN_PESOS, k=1)[0]

        # Cantidad de items en la venta (1 a 5, la mayoría 1 o 2)
        num_items = random.choices([1, 2, 3, 4, 5], weights=[0.55, 0.25, 0.12, 0.05, 0.03], k=1)[0]

        # Filtrar catálogo elegible si es en los últimos 30 días (EXCLUIR PRODUCTOS SIN VENTAS 30 DÍAS)
        if is_last_30_days:
            eligible_indices = [i for i in range(num_products) if i not in stagnant_indices]
        else:
            eligible_indices = list(range(num_products))

        eligible_weights = [product_weights[i] for i in eligible_indices]

        # Seleccionar productos para esta venta sin repetición interna
        k_items = min(num_items, len(eligible_indices))
        chosen_indices = set()
        chosen_products = []

        # Para asegurar reembolsos concentrados: si aún faltan candidatos a reembolso,
        # inyectamos un producto problemático en algunas ventas
        inject_problematic = False
        if len(refund_candidates) < (total_refunds * 1.5) and random.random() < 0.25:
            inject_problematic = True
            prob_prod = random.choice(problematic_products)
            chosen_products.append(prob_prod)
            chosen_indices.add(prob_prod["idx"] - 1)

        while len(chosen_products) < k_items:
            pick_idx = random.choices(eligible_indices, weights=eligible_weights, k=1)[0]
            if pick_idx not in chosen_indices:
                chosen_indices.add(pick_idx)
                chosen_products.append(products[pick_idx])

        # Construir detalles de venta
        vta_total = 0.0
        has_problematic = False

        for prod in chosen_products:
            if prod["ref"] in problematic_refs:
                has_problematic = True

            # Cantidad por producto: normalmente 1, raramente 2 o 3
            cant = random.choices([1, 2, 3], weights=[0.82, 0.14, 0.04], k=1)[0]
            precio_unit = prod["price"]
            costo_unit = prod["cost"]
            subtot = round(precio_unit * cant, 2)
            vta_total += subtot

            details_records.append({
                "entidad": "DETALLE_VENTA",
                "ref": f"DET-{code}-{det_counter:06d}",
                "ref_venta": vta_ref,
                "ref_producto": prod["ref"],
                "sku": prod["sku"],
                "cantidad": cant,
                "precio_unitario": f"{precio_unit:.2f}",
                "costo": f"{costo_unit:.2f}",
                "subtotal": f"{subtot:.2f}",
                "activo": "true"
            })
            det_counter += 1

        vta_total = round(vta_total, 2)

        # Estado inicial del pedido
        estado = random.choices(ESTADOS_VENTA, weights=ESTADOS_VENTA_PESOS, k=1)[0]

        sale_obj = {
            "entidad": "VENTA",
            "ref": vta_ref,
            "ref_cliente": customer["ref"],
            "ref_vendedor": seller["ref"],
            "numero_pedido": ped_num,
            "total": f"{vta_total:.2f}",
            "estado": estado,
            "metodo_pago": metodo_pago,
            "canal_origen": canal,
            "fecha": fecha_str,
            "total_val": vta_total,
            "dt": sale_dt,
            "has_problematic": has_problematic
        }
        sales_records.append(sale_obj)

        if has_problematic and estado == "COMPLETADO":
            refund_candidates.append(sale_obj)

    # 4. Asignar los reembolsos concentrados en los productos problemáticos
    # Tomamos exactamente total_refunds de los candidatos problemáticos
    if len(refund_candidates) < total_refunds:
        # Si faltan candidatos, completamos con ventas adicionales
        extra_needed = total_refunds - len(refund_candidates)
        extras = [s for s in sales_records if s["estado"] == "COMPLETADO" and s not in refund_candidates]
        refund_candidates.extend(extras[:extra_needed])

    selected_refund_sales = random.sample(refund_candidates, total_refunds)

    refunds_records = []
    for r_idx, vta in enumerate(selected_refund_sales, 1):
        rem_ref = f"REM-{code}-{r_idx:04d}"

        # Fecha de reembolso: 2 horas a 5 días después de la venta (máximo hoy)
        refund_delay_hours = random.randint(2, 72)
        refund_dt = vta["dt"] + datetime.timedelta(hours=refund_delay_hours)
        if refund_dt > base_date:
            refund_dt = base_date - datetime.timedelta(minutes=random.randint(5, 60))

        refund_fecha_str = refund_dt.strftime("%Y-%m-%d %H:%M:%S")

        # Marcar la venta en el CSV como REEMBOLSADO
        vta["estado"] = "REEMBOLSADO"

        refunds_records.append({
            "entidad": "REEMBOLSO",
            "ref": rem_ref,
            "ref_venta": vta["ref"],
            "monto": f"{vta['total_val']:.2f}",
            "fecha": refund_fecha_str,
            "metodo_pago": vta["metodo_pago"],
            "estado": "REEMBOLSADO",
            "activo": "true"
        })

    return sales_records, details_records, refunds_records


# ─────────────────────────────────────────────────────────────────────────────
# ESCRITURA Y SERIALIZACIÓN DEL CSV
# ─────────────────────────────────────────────────────────────────────────────

def write_store_csv(output_path, categories, products, customers, sellers, sales, details, refunds):
    """
    Escribe el archivo CSV ordenado por dependencias relacionales:
      1. CATEGORIA (raíces primero, luego hijas)
      2. PRODUCTO
      3. CLIENTE
      4. VENDEDOR
      5. VENTA
      6. DETALLE_VENTA
      7. REEMBOLSO
    """
    os.makedirs(os.path.dirname(output_path), exist_ok=True)

    with open(output_path, mode="w", encoding="utf-8", newline="") as f:
        writer = csv.writer(f)
        writer.writerow(CSV_HEADERS)

        # 1. CATEGORIAS (Primero raíces sin parent, luego hijas)
        cat_roots = [c for c in categories if c["parent"] is None]
        cat_children = [c for c in categories if c["parent"] is not None]

        for c in cat_roots + cat_children:
            row = [
                "CATEGORIA",         # entidad
                c["ref"],            # ref
                c["parent"] or "",   # ref_padre
                "",                  # ref_categoria
                "",                  # ref_cliente
                "",                  # ref_vendedor
                "",                  # ref_venta
                "",                  # ref_producto
                c["name"],           # nombre
                c["desc"],           # descripcion
                "",                  # sku
                "",                  # precio
                "",                  # costo
                "",                  # stock
                "",                  # ci_nit
                "",                  # email
                "",                  # telefono
                "",                  # cargo
                "",                  # salario
                "",                  # fecha
                "",                  # numero_pedido
                "",                  # total
                "",                  # monto
                "",                  # estado
                "",                  # metodo_pago
                "",                  # canal_origen
                "",                  # cantidad
                "",                  # precio_unitario
                "",                  # subtotal
                "true"               # activo
            ]
            writer.writerow(row)

        # 2. PRODUCTOS
        for p in products:
            row = [
                "PRODUCTO",          # entidad
                p["ref"],            # ref
                "",                  # ref_padre
                p["cat_ref"],        # ref_categoria
                "",                  # ref_cliente
                "",                  # ref_vendedor
                "",                  # ref_venta
                "",                  # ref_producto
                p["name"],           # nombre
                p["desc"],           # descripcion
                p["sku"],            # sku
                f"{p['price']:.2f}", # precio
                f"{p['cost']:.2f}",  # costo
                str(p["stock"]),     # stock
                "",                  # ci_nit
                "",                  # email
                "",                  # telefono
                "",                  # cargo
                "",                  # salario
                "",                  # fecha
                "",                  # numero_pedido
                "",                  # total
                "",                  # monto
                "",                  # estado
                "",                  # metodo_pago
                "",                  # canal_origen
                "",                  # cantidad
                "",                  # precio_unitario
                "",                  # subtotal
                "true"               # activo
            ]
            writer.writerow(row)

        # 3. CLIENTES
        for c in customers:
            row = [
                "CLIENTE",           # entidad
                c["ref"],            # ref
                "",                  # ref_padre
                "",                  # ref_categoria
                "",                  # ref_cliente
                "",                  # ref_vendedor
                "",                  # ref_venta
                "",                  # ref_producto
                c["name"],           # nombre
                "",                  # descripcion
                "",                  # sku
                "",                  # precio
                "",                  # costo
                "",                  # stock
                c["ci_nit"],         # ci_nit
                c["email"],          # email
                c["phone"],          # telefono
                "",                  # cargo
                "",                  # salario
                c["birth_date"],     # fecha (fecha de nacimiento YYYY-MM-DD)
                "",                  # numero_pedido
                "",                  # total
                "",                  # monto
                "",                  # estado
                "",                  # metodo_pago
                "",                  # canal_origen
                "",                  # cantidad
                "",                  # precio_unitario
                "",                  # subtotal
                "true"               # activo
            ]
            writer.writerow(row)

        # 4. VENDEDORES
        for v in sellers:
            row = [
                "VENDEDOR",          # entidad
                v["ref"],            # ref
                "",                  # ref_padre
                "",                  # ref_categoria
                "",                  # ref_cliente
                "",                  # ref_vendedor
                "",                  # ref_venta
                "",                  # ref_producto
                v["name"],           # nombre
                "",                  # descripcion
                "",                  # sku
                "",                  # precio
                "",                  # costo
                "",                  # stock
                "",                  # ci_nit
                v["email"],          # email
                v["phone"],          # telefono
                v["cargo"],          # cargo
                f"{v['salario']:.2f}", # salario
                "",                  # fecha
                "",                  # numero_pedido
                "",                  # total
                "",                  # monto
                "",                  # estado
                "",                  # metodo_pago
                "",                  # canal_origen
                "",                  # cantidad
                "",                  # precio_unitario
                "",                  # subtotal
                "true"               # activo
            ]
            writer.writerow(row)

        # 5. VENTAS
        for s in sales:
            row = [
                "VENTA",             # entidad
                s["ref"],            # ref
                "",                  # ref_padre
                "",                  # ref_categoria
                s["ref_cliente"],    # ref_cliente
                s["ref_vendedor"],   # ref_vendedor
                "",                  # ref_venta
                "",                  # ref_producto
                "",                  # nombre
                "",                  # descripcion
                "",                  # sku
                "",                  # precio
                "",                  # costo
                "",                  # stock
                "",                  # ci_nit
                "",                  # email
                "",                  # telefono
                "",                  # cargo
                "",                  # salario
                s["fecha"],          # fecha (YYYY-MM-DD HH:mm:ss)
                s["numero_pedido"],  # numero_pedido
                s["total"],          # total
                "",                  # monto
                s["estado"],         # estado
                s["metodo_pago"],    # metodo_pago
                s["canal_origen"],   # canal_origen
                "",                  # cantidad
                "",                  # precio_unitario
                "",                  # subtotal
                "true"               # activo
            ]
            writer.writerow(row)

        # 6. DETALLES DE VENTA
        for d in details:
            row = [
                "DETALLE_VENTA",     # entidad
                d["ref"],            # ref
                "",                  # ref_padre
                "",                  # ref_categoria
                "",                  # ref_cliente
                "",                  # ref_vendedor
                d["ref_venta"],      # ref_venta
                d["ref_producto"],   # ref_producto
                "",                  # nombre
                "",                  # descripcion
                d["sku"],            # sku
                "",                  # precio
                d["costo"],          # costo
                "",                  # stock
                "",                  # ci_nit
                "",                  # email
                "",                  # telefono
                "",                  # cargo
                "",                  # salario
                "",                  # fecha
                "",                  # numero_pedido
                "",                  # total
                "",                  # monto
                "",                  # estado
                "",                  # metodo_pago
                "",                  # canal_origen
                str(d["cantidad"]),  # cantidad
                d["precio_unitario"],# precio_unitario
                d["subtotal"],       # subtotal
                "true"               # activo
            ]
            writer.writerow(row)

        # 7. REEMBOLSOS
        for r in refunds:
            row = [
                "REEMBOLSO",         # entidad
                r["ref"],            # ref
                "",                  # ref_padre
                "",                  # ref_categoria
                "",                  # ref_cliente
                "",                  # ref_vendedor
                r["ref_venta"],      # ref_venta
                "",                  # ref_producto
                "",                  # nombre
                "",                  # descripcion
                "",                  # sku
                "",                  # precio
                "",                  # costo
                "",                  # stock
                "",                  # ci_nit
                "",                  # email
                "",                  # telefono
                "",                  # cargo
                "",                  # salario
                r["fecha"],          # fecha
                "",                  # numero_pedido
                "",                  # total
                r["monto"],          # monto
                r["estado"],         # estado
                r["metodo_pago"],    # metodo_pago
                "",                  # canal_origen
                "",                  # cantidad
                "",                  # precio_unitario
                "",                  # subtotal
                "true"               # activo
            ]
            writer.writerow(row)


# ─────────────────────────────────────────────────────────────────────────────
# FUNCIÓN PRINCIPAL ORQUESTADORA
# ─────────────────────────────────────────────────────────────────────────────

def main():
    parser = argparse.ArgumentParser(description="Generador reproducible de datos demo CSV para tiendas SaaS.")
    parser.add_argument("--seed", type=int, default=42, help="Semilla pseudoaleatoria fija para reproducibilidad.")
    parser.add_argument("--out-dir", type=str, default="demo-data", help="Directorio de salida para los 3 archivos CSV.")
    parser.add_argument("--sales-count", type=int, default=3500, help="Cantidad de ventas por tienda (3000 a 5000).")
    parser.add_argument("--refunds-count", type=int, default=200, help="Cantidad de reembolsos por tienda (150 a 300).")
    parser.add_argument("--customers-count", type=int, default=360, help="Cantidad de clientes por tienda (300 a 500).")
    parser.add_argument("--base-date", type=str, default="2026-11-15 21:00:00", help="Fecha base actual de referencia (YYYY-MM-DD HH:mm:ss).")
    args = parser.parse_args()

    # Fijar semilla para reproducibilidad total
    random.seed(args.seed)

    base_dt = datetime.datetime.strptime(args.base_date, "%Y-%m-%d %H:%M:%S")
    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    print("=" * 80)
    print("  GENERADOR DE DATOS DE DEMOSTRACIÓN MULTI-TIENDA (SAAS ECOMMERCE)")
    print(f"  Semilla fija: {args.seed} | Fecha base: {args.base_date}")
    print(f"  Directorio destino: {out_dir.resolve()}")
    print("=" * 80)

    stores = [
        {
            "filename": "tienda_electrodomesticos.csv",
            "store_data": DATA_ELECTRODOMESTICOS,
            "product_builder": build_products_electrodomesticos,
            "cust_start_id": 1001,
        },
        {
            "filename": "tienda_ropa.csv",
            "store_data": DATA_ROPA,
            "product_builder": build_products_ropa,
            "cust_start_id": 3001,
        },
        {
            "filename": "tienda_zapatos.csv",
            "store_data": DATA_ZAPATOS,
            "product_builder": build_products_zapatos,
            "cust_start_id": 5001,
        }
    ]

    summary_results = []

    for s_info in stores:
        fn = s_info["filename"]
        s_data = s_info["store_data"]
        p_builder = s_info["product_builder"]
        cust_id_start = s_info["cust_start_id"]

        print(f"\n[+] Generando datos para '{s_data['store_name']}' -> {fn}...")

        # 1. Catálogo
        categories = s_data["categories"]
        products = p_builder()
        sellers = s_data["sellers"]

        # 2. Clientes (sin solapamiento entre tiendas)
        customers = generate_customers(s_data, count=args.customers_count, start_id=cust_id_start)

        # 3. Ventas y Reembolsos con lógica viva de Dashboard
        sales, details, refunds = generate_sales_and_refunds(
            s_data,
            products,
            customers,
            sellers,
            total_sales=args.sales_count,
            total_refunds=args.refunds_count,
            base_date=base_dt
        )

        # 4. Escribir CSV
        file_path = out_dir / fn
        write_store_csv(file_path, categories, products, customers, sellers, sales, details, refunds)

        file_size_kb = file_path.stat().st_size / 1024.0

        summary = {
            "archivo": fn,
            "tienda": s_data["store_name"],
            "tamano_kb": f"{file_size_kb:.1f} KB",
            "categorias": len(categories),
            "productos": len(products),
            "clientes": len(customers),
            "vendedores": len(sellers),
            "ventas": len(sales),
            "detalles_venta": len(details),
            "reembolsos": len(refunds),
            "total_filas": len(categories) + len(products) + len(customers) + len(sellers) + len(sales) + len(details) + len(refunds)
        }
        summary_results.append(summary)

        print(f"    ✓ Categorías:      {summary['categorias']:>6}")
        print(f"    ✓ Productos:       {summary['productos']:>6}")
        print(f"    ✓ Clientes:        {summary['clientes']:>6}")
        print(f"    ✓ Vendedores:      {summary['vendedores']:>6}")
        print(f"    ✓ Ventas:          {summary['ventas']:>6}")
        print(f"    ✓ Detalles Venta:  {summary['detalles_venta']:>6}")
        print(f"    ✓ Reembolsos:      {summary['reembolsos']:>6}")
        print(f"    ──────────────────────────────")
        print(f"    Total Filas:       {summary['total_filas']:>6} (Tamaño: {summary['tamano_kb']})")

    print("\n" + "=" * 80)
    print("  RESUMEN GENERAL DE ARCHIVOS PRODUCIDOS")
    print("=" * 80)
    print(f"{'Archivo':<30} | {'Cat':<5} | {'Prod':<6} | {'Cli':<5} | {'Ven':<5} | {'Ventas':<7} | {'Detalles':<8} | {'Reemb':<6} | {'Total':<7}")
    print("-" * 90)
    for res in summary_results:
        print(f"{res['archivo']:<30} | {res['categorias']:<5} | {res['productos']:<6} | {res['clientes']:<5} | {res['vendedores']:<5} | {res['ventas']:<7} | {res['detalles_venta']:<8} | {res['reembolsos']:<6} | {res['total_filas']:<7}")
    print("=" * 80)


if __name__ == "__main__":
    main()
