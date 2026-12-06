# Roadmap — Clientes, Proveedores y copia en la nube

> Plan de trabajo. **Fase 1 hecha el 29/09/2026** (ver al final de cada fase); las fases 2
> y 3 siguen pendientes. Las decisiones tomadas acá son las que se implementaron.
>
> Otros roadmaps del repo (`AUDITORIA-Y-ROADMAP-MOVIL.md`,
> `UI-ESCRITORIO-ANALISIS-Y-ROADMAP-MOVIL.md`) están cerrados y son de otra etapa.

---

## 0. Prioridad actual (01/10/2026)

**Primero va la interfaz, no las funciones nuevas.** Decidido el 01/10/2026: antes de la
Fase 2 (historial y cuenta corriente) se hace el trabajo de las secciones **12 — responsive**
y **13 — fluidez**. Razón: la app ya se puede instalar en tablet y en Chromebook, y una
función más no sirve de nada en una pantalla donde el texto cruza de punta a punta o el
listado de movimientos se traba.

Orden de trabajo, los primeros tres en una sola tanda:

| # | Trabajo | Sección | Estado |
|---|---|---|---|
| 1 | Ancho máximo del contenido en las 23 pantallas | 12, Paso 1 | ✅ hecho el 01/10/2026 |
| 2 | Diálogos con scroll | 12, transversal | ✅ hecho el 01/10/2026 |
| 3 | `LazyColumn` en Finanzas | 13, Paso 1 | ✅ hecho el 01/10/2026 |
| 4 | Revisión con el texto del sistema al 200 % | 12, transversal | ✅ hecho el 03/10/2026 |
| 5 | Baseline Profile | 13, Paso 2 | ✅ hecho el 03/10/2026 |
| 6 | `WindowSizeClass` y grillas | 12, Paso 2 | ⛔ diseño por pantalla |
| 7 | Medición (`macrobenchmark`, estabilidad de Compose) | 13, Paso 3 | ✅ hecho el 03/10/2026 |
| 8 | Navegación adaptativa (`NavigationRail`) | 12, Paso 3 | ⛔ último: es el que rompe la navegación |

Los puntos 1 a 4 se vieron corriendo en un emulador de teléfono (Pixel 7, API 36) el
03/10/2026, con el plan Pro y con el plan Gratis. Falta verlos en una tablet.

**Lo que salió del punto 4** (revisión a `font_scale 2.0`), ya arreglado el mismo día:

| Qué se rompía | Dónde | Cómo quedó |
|---|---|---|
| El título de la barra superior se iba a dos renglones y el segundo quedaba tapado: se leía "Movimient" | las 23 pantallas | `TituloBarra`, con tope de escala y ellipsis |
| La fila de movimientos dejaba al concepto cuatro letras por renglón ("Sue / ldo", "Ban / co · / 03/1 / 0/20 / 26") | `MovimientoRow` | se apila: concepto arriba, monto y "Anular" abajo |
| Las fechas del filtro se partían a mitad de número ("01/10/20" y abajo "26"), que se lee como otra fecha | `FinanzasScreen`, `FechaPicker` | los dos selectores se apilan a todo el ancho; el texto nunca parte |
| Las etiquetas de la barra inferior se partían ("Movimi / entos") | `BarraInferior` | tope de escala más bajo: palabra entera y chica antes que grande y cortada |

El umbral vive una sola vez en `ESCALA_APILADO` (`core/ui/components/EscalaTexto.kt`), así la
app cambia de forma toda junta. Reportes aguanta el 200 % sin tocar nada: dona, leyenda y
barras de 12 meses escalan bien.

La fila de accesos de Finanzas (Cuentas, Categorías, Recurrentes…) **no** es un defecto: tiene
`horizontalScroll` y el corte contra el borde derecho es el indicador de que hay más.

Las secciones 9 y 10 (Drive, códigos promocionales) quedan **detrás** de
esto. La Fase 2 arranca cuando los puntos 1 a 5 estén probados en emulador.

---

## 1. Por qué

De las cuatro funciones que sostienen la suscripción (`PLANES.md`), tres ya están:

| Roadmap Pro | Estado |
|---|---|
| Control de stock | ✅ hecho con el catálogo de productos |
| **Clientes** | ⛔ este documento |
| **Proveedores** | ⛔ este documento |
| Estadísticas avanzadas | ⛔ depende de las dos anteriores |

Clientes y proveedores son la **base de las estadísticas**: sin ellos no hay "mejor
cliente", ni "cuánto le compro a cada proveedor", ni cuenta corriente. Son las dos piezas
que faltan para que Pro deje de ser "pagar por más negocios".

---

## 2. Con qué se arranca (lo que ya existe)

| Pieza | Hoy | Qué implica |
|---|---|---|
| Tabla `contacto` | `id`, `nombre`, `createdAt`. Índice **único por nombre**, **sin `negocioId`** | Es la semilla, pero el único global choca con multi-negocio: dos negocios no pueden tener un "Juan" cada uno |
| `deuda.nombre` | Texto libre, autocompletado desde `contacto` | Hay que poder asociarla a un cliente sin romper las deudas viejas |
| `factura.cliente` / `factura.documento` | Texto **congelado** al emitir | Se conserva tal cual; el vínculo se agrega aparte |
| `egreso` | No tiene proveedor | Hay que agregarlo opcional |
| Patrón de capa | Entity → Dao → Mapper → Repository(+Impl con `flatMapLatest` sobre `NegocioActual`) → UseCase → ViewModel → Screen, más el alta en `AppContainer` | Copiar el de productos; ver `ProductoRepositoryImpl` y `ProductoUseCases` |
| Bloque Pro del menú | `DESTINOS_PRO` en `DestinosNav.kt`, con candado si el plan es Gratis | Las dos pantallas nuevas se suman a esa lista y heredan el gate |

---

## 3. Decisiones ya tomadas

**Una sola tabla, no dos.** `contacto` pasa a tener un campo `tipo`
(`cliente` | `proveedor` | `ambos`). En un kiosco o un taller, el mismo tipo te compra y te
vende: con dos tablas habría que cargarlo dos veces y las estadísticas nunca cerrarían. Las
pantallas sí son dos, filtrando por `tipo`.

**El histórico no se toca.** Las facturas ya emitidas siguen guardando el nombre y el
documento del cliente como texto. El vínculo (`clienteId`) es **opcional y nuevo**: sirve
para el historial de acá en adelante, no para reescribir el pasado. Mismo criterio que con
los productos borrados.

**Cuenta corriente derivada, no una tabla de saldos.** El saldo de un cliente se **calcula**
(facturas a crédito − pagos recibidos). Un campo `saldo` guardado se desincroniza con la
primera factura que se borre; ya se pagó ese error con otros totales.

**El contacto pasa a ser por negocio.** Se agrega `negocioId` y se cambia el único global
por un índice único `(negocioId, nombre)`. Sin esto, el contacto de un negocio aparece en
el selector de otro.

**Gate Pro en el caso de uso, no en la pantalla.** Igual que `GuardarProductoUseCase`: la
pantalla se ve, el candado salta al guardar y ofrece ir a Planes.

---

## 4. Esquema propuesto (base v15)

`MIGRATION_14_15`, migración real (nunca destructiva). SQLite < 3.35 no tiene `DROP
COLUMN` y `minSdk` es 26: para cambiar el índice único de `contacto` hay que **recrear la
tabla**, como se hizo en `MIGRATION_12_13`.

```
contacto  (recreada)
  id, negocioId, nombre, tipo,            -- "cliente" | "proveedor" | "ambos"
  documento, telefono, email, direccion,  -- todos opcionales, "" por defecto
  nota, createdAt
  índice único (negocioId, nombre)  ->  ix_contacto_negocio_nombre

factura   (columna nueva)
  clienteId INTEGER NULL

egreso    (columna nueva)
  proveedorId INTEGER NULL

deuda     (columna nueva)
  contactoId INTEGER NULL

pago_contacto  (tabla nueva, fase 2)
  id, negocioId, contactoId, montoCentavos, fecha, cuenta, nota, createdAt
  índice (contactoId) -> ix_pago_contacto_contacto
```

Los datos de la `contacto` actual se copian con `tipo = 'cliente'` y `negocioId = 1`: hoy
solo se usan para autocompletar deudas a cobrar, que son clientes.

⚠️ **Room valida los índices al abrir.** El nombre del índice en la entidad tiene que ser
idéntico al de la migración o la app crashea al arrancar, y el compilador no lo detecta
(Lecciones, punto 1).

---

## 5. Fases

Cada fase se termina, se prueba **en emulador** (no solo compila) y recién ahí empieza la
siguiente.

### Fase 1 — Ficha y listado ✅ (29/09/2026)

- Entidad, DAO, mapper, repositorio y casos de uso de `contacto`, copiando el vertical de
  productos.
- `MIGRATION_14_15` con la recreación de `contacto` y las tres columnas nuevas.
- Pantallas `ClientesScreen` y `ProveedoresScreen`: buscador, alta, edición, borrado.
  Una sola pantalla parametrizada por `tipo` si el contenido termina siendo el mismo.
- Alta desde donde ya se escribe el nombre a mano: factura y deuda.
- Rutas nuevas en `Destination` y alta en `DESTINOS_PRO` (heredan el candado).
- Cascada al borrar un negocio: `NegocioDao.eliminarConDatos` tiene que llevarse también
  los contactos y sus pagos.

**Hecho cuando**: se carga un cliente, se lo elige al facturar, y la factura queda
vinculada; borrar el negocio se lleva todo.

**Cómo quedó.** Base **v15** con `MIGRATION_14_15`: `contacto` recreada (negocio, tipo y
datos de contacto, único por `(negocioId, nombre)`), más `factura.clienteId`,
`egreso.proveedorId` y `deuda.contactoId`, los tres opcionales y en NULL. Los contactos que
había pasaron al negocio 1 como clientes.

Una sola pantalla (`features/contactos/`) para las dos listas, con el tipo como parámetro
del ViewModel. En el menú, Clientes y Proveedores entraron al bloque Pro, que además ahora
scrollea: con cuatro filas el menú ya no entra en un teléfono y Facturas quedaba fuera.

El **alta automática** quedó en `EmitirFacturaUseCase`: al emitir se crea la ficha con el
nombre escrito y la factura guarda su `clienteId`. Si el nombre ya existía se reusa, y si
estaba cargado como proveedor pasa a "ambos" en vez de duplicarse. Esa alta rápida **no**
pide Pro (anotar a quién le fiaste es parte del uso personal); el candado está en la ficha
completa.

Borrar un contacto deja los vínculos en NULL y no toca el historial: la factura sigue
mostrando el nombre con el que se emitió.

Probado en emulador: migración sobre la base con datos, alta y borrado de ficha, y una
factura que creó sola el cliente "Panaderia-Ana".

### Fase 2 — Historial y cuenta corriente

- Ficha con historial: facturas del cliente / compras al proveedor, ordenadas por fecha.
- Facturas a crédito: campo "pagada" o cobro parcial, con la tabla `pago_contacto`.
- Saldo calculado y semáforo en el listado (quién debe, cuánto, desde cuándo).
- Deudas a pagar del proveedor, reusando lo que ya hace "Quién me debe" pero al revés.

**Hecho cuando**: el saldo de un cliente coincide con las facturas impagas menos los pagos,
y sigue coincidiendo después de borrar una factura.

### Fase 3 — Estadísticas (el cuarto punto del roadmap Pro)

- Mejor cliente del período, proveedor con más compras, producto más vendido.
- Rentabilidad: precio de venta contra costo. **Requiere un campo de costo en el producto**,
  que hoy no existe: entra acá o en una fase propia.

---

## 6. Dónde toca cada cosa

| Archivo | Qué cambia |
|---|---|
| `data/local/ContactoEntity.kt` / `ContactoDao.kt` | Reescritura completa (hoy el DAO solo devuelve nombres) |
| `data/local/Migraciones.kt` | `MIGRATION_14_15` |
| `data/local/TallerDatabase.kt` | Versión 15, entidades y DAOs nuevos |
| `data/local/NegocioDao.kt` | Cascada: contactos y pagos |
| `data/local/FacturaEntity.kt`, `EgresoEntity.kt`, `DeudaEntity.kt` | Columna de vínculo |
| `domain/model/`, `domain/repository/`, `domain/usecase/` | Vertical nuevo, con gate Pro en los casos de uso de guardado |
| `core/di/AppContainer.kt` | Repositorios y casos de uso |
| `core/navigation/Destination.kt`, `DestinosNav.kt`, `TallerApp.kt` | Rutas y bloque Pro |
| `core/ui/icons/IconosApp.kt` | Dos íconos Tabler nuevos (`users` y `truck`) |
| `features/clientes/`, `features/proveedores/` | Pantallas y ViewModels |
| `features/facturas/`, `features/deudas/` | Selector de contacto en vez de texto libre |
| `PLANES.md`, `README-CONTEXTO.md` | Actualizar al cerrar cada fase |

---

## 7. Fuera de alcance

Para que el trabajo termine: **no** entran en estas fases la sincronización en la nube, el
envío de la factura por correo o WhatsApp desde la ficha, los recordatorios automáticos de
cobro, ni la importación de contactos del teléfono. La agenda del teléfono además pediría
un permiso nuevo y cambiaría la declaración de "no recopila datos" de Play, que hoy está
enviada así.

---

## 8. Riesgos

1. **El índice único de `contacto`.** Es el único cambio que toca datos existentes. Recrear
   la tabla y probar la migración con una base que ya tenga contactos, no con una vacía.
2. **Contactos repetidos.** Al pasar de texto libre a ficha, el mismo cliente puede estar
   escrito de tres formas en deudas viejas. No se hace merge automático: se ofrece elegir
   uno existente al cargar, y listo.
3. **Rentabilidad sin costo.** La fase 3 no se puede cerrar sin agregar el costo al
   producto; conviene decidirlo antes de empezar la fase 2 para no migrar dos veces.
4. **Alcance.** Clientes y proveedores son la puerta a un CRM entero. Lo que sostiene la
   suscripción es saber a quién le vendés y cuánto te debe, no un embudo de ventas.

---

## 9. Pendiente — copia automática a Google Drive

> Anotado el 30/09/2026. **No empezado.** La copia manual (`core/backup/CopiaSeguridad.kt`,
> exportar/restaurar un `.zip`) ya está y resuelve el caso grave: no perder los datos al
> reinstalar o cambiar de teléfono. Esto es el paso siguiente, que es comodidad.

### Qué sería

El usuario entra con su cuenta de Google y la app sube **el mismo `.zip` que ya genera** a
`appDataFolder`, una carpeta oculta de **su** Drive. Una vez por semana, con WorkManager.

`appDataFolder` y no una carpeta normal: no ocupa la cuota visible del usuario, no aparece
mezclada con sus archivos, y ninguna otra app puede leerla. Tampoco la vemos nosotros: no
hay servidor de por medio.

### Trabajo

| Parte | Esfuerzo |
|---|---|
| Código: sign-in, subida a `appDataFolder`, WorkManager semanal, elegir copia al restaurar | 2-3 h |
| Google Cloud Console: proyecto, pantalla de consentimiento OAuth, **SHA-1 de la firma de Play** (el de Google, no el del keystore local, porque la firma de apps está aceptada) | Trámite |
| Posible **verificación de OAuth**: `drive.appdata` puede caer como scope sensible (video de demostración, semanas de espera) | Trámite, bloquea producción |
| Play: rehacer **Seguridad de los datos** (hoy declara "no recopila nada"), sumar el permiso de red, actualizar la política de privacidad | Trámite |

El código es lo barato. Lo que puede demorar semanas son la verificación de OAuth y la
revisión de Play, y hasta que eso pase la función no puede salir a producción.

### Alternativa de bajo costo (hacer primero si hay poco tiempo)

Un **recordatorio semanal** con WorkManager: una notificación "guardá una copia" que abre
directo el selector de exportación. Sin red, sin OAuth, sin tocar ninguna declaración de
Play, y cubre el mismo riesgo para quien se acuerde de tocar la notificación. Media hora.

### Cuando se haga

- Que la subida no sea silenciosa: hay que poder ver cuándo fue la última copia y apagarla.
- Guardar dos o tres copias rotativas, no una sola: una copia semanal que pise a la anterior
  también propaga un borrado accidental.
- Si Play pide declarar recopilación de datos, decirlo con todas las letras en la ficha: el
  argumento de venta hoy es que la app no manda nada a ningún lado.

---

## 10. Pendiente — regalar la suscripción (códigos promocionales)

> Anotado el 30/09/2026. **No empezado.** Caso concreto: regalarle un año de Pro a los
> probadores y a gente cercana.

**Casi no hay código.** Esto lo resuelve Google Play, no la app: los códigos promocionales se
crean en Play Console y se canjean en la Play Store ("Canjear código", o un enlace directo).
Cuando el usuario canjea, Play le da la suscripción y la app se entera sola por el camino que
ya existe: `FacturacionPlay` consulta las compras activas al iniciar y escribe en `EstadoPlan`.
Un código canjeado es una compra más.

### Lo que hay que hacer

1. En Play Console, crear una **oferta promocional** sobre el plan base (`mensual` o `anual`)
   con el período de regalo, y generar los códigos.
2. Verificar ahí mismo los **límites vigentes**: cuántos códigos por período, si valen solo
   para quien nunca tuvo la suscripción, y si el país tiene que coincidir. Google los cambia
   seguido; no anotar acá un número que después queda viejo.
3. Repartir los códigos. Nada más.

### Lo único que podría tocarse en la app

Una fila en Planes que diga "¿Tenés un código?" y abra la pantalla de canje de Play
(`https://play.google.com/redeem?code=`). Es cosmético: sin eso, el código se canjea igual
desde la Play Store. Media hora si se quiere.

### Ojo

- Para los **probadores de la prueba cerrada** no hace falta código: la lista de *pruebas de
  licencia* de Play ya les permite comprar sin que se les cobre. El código sirve para regalar
  de verdad, fuera de la prueba.
- Un año regalado es un año que no entra. Para gente cercana está bien; como forma de
  conseguir usuarios, no.

---

## 11. Gastos compartidos (antes "modo viaje") — decidido el 06/12/2026

> Anotado el 30/09/2026 como idea. **Decidido el 06/12/2026**: se porta el núcleo de la app
> **Dividir Gastos** (`C:/Proyectos/Dividir gastos`, MVP terminado y sin publicar), que ya
> resolvía esto con tests. Esa app **no se publica**: la función vive acá.

### Decisiones

| Tema | Decisión |
|---|---|
| Plan | **Gratis.** Es finanzas personales, la mitad gratuita (`PLANES.md`). Sin gate Pro. |
| Alcance | Núcleo + pagos: grupos, participantes, gastos en partes iguales o montos exactos, saldos, deudas simplificadas, registrar pagos y compartir el resumen en PDF. |
| Negocio | **Globales**: un grupo no pertenece a ningún negocio y se ve igual con cualquier negocio activo. |
| Moneda | La de la app (`Dinero.simbolo`). Sin moneda por grupo. |
| Nombre en la app | "Gastos compartidos". Sirve para un viaje, un asado o la casa, no solo viajes. |

### Lo que entra

- **Grupo**: nombre (hasta 50 caracteres) y al menos un participante. Renombrar y eliminar
  (borra todo lo del grupo, con confirmación).
- **Participantes**: nombres escritos a mano (hasta 40, sin repetir dentro del grupo, sin
  distinguir mayúsculas). Se agregan y renombran en cualquier momento. Solo se eliminan si no
  aparecen en ningún gasto ni pago. Sin contactos del teléfono (pediría un permiso).
- **Gasto**: concepto (hasta 80), monto, fecha, quién pagó y reparto:
  - **Partes iguales** entre todos o algunos. Los centavos que sobran van uno a uno a los
    primeros participantes en el orden del grupo: $100 entre 3 = 33,34 + 33,33 + 33,33.
  - **Montos exactos** por persona. La suma tiene que dar el total; la pantalla muestra cuánto
    falta o sobra.
- **Pago** entre dos participantes distintos: monto, fecha y nota opcional (hasta 200).
- **Saldos**: por persona, cuánto puso, cuánto le tocaba y el saldo
  (`puso − le tocaba + pagó − recibió`). Los saldos del grupo siempre suman 0.
- **Para quedar a mano**: transferencias sugeridas. El mayor deudor le paga al mayor acreedor
  hasta cerrar; como mucho n−1 transferencias, siempre las mismas para los mismos datos. Cada
  una tiene "Registrar pago", que abre el pago ya completo.
- **Compartir**: PDF de una página con el total, los saldos y las transferencias, con el
  generador que ya existe.

### Lo que queda afuera a propósito

Que cada participante cargue desde su teléfono (pide servidor y cuentas), moneda por grupo,
historial de actividad, exportar CSV, pasar "mi parte" a Movimientos (anotado como idea para
después) y la app de escritorio (no tiene esta función; su copia `.zip` ya rechaza las bases
de Android porque su esquema es el 9).

### Esquema (base v16, `MIGRATION_15_16`)

Solo tablas nuevas; no toca datos existentes. La copia de seguridad copia el archivo de la
base, así que las tablas entran solas.

```
compartido_grupo         id, nombre, createdAt
compartido_participante  id, grupoId, nombre, createdAt
                         índice (grupoId) -> ix_compartido_participante_grupo
compartido_gasto         id, grupoId, pagadorId, concepto, montoCentavos, fecha,
                         reparto ("IGUAL" | "EXACTO"), createdAt
                         índice (grupoId) -> ix_compartido_gasto_grupo
compartido_parte         id, gastoId, participanteId, montoCentavos
                         índice (gastoId) -> ix_compartido_parte_gasto
compartido_pago          id, grupoId, deId, aId, montoCentavos, fecha, nota, createdAt
                         índice (grupoId) -> ix_compartido_pago_grupo
```

El orden de los participantes es el de alta (`id`). Guardar un gasto reemplaza sus partes en
una transacción; eliminar un grupo borra sus cinco tablas en otra.

### Pantallas

- **Gastos compartidos** (menú lateral y acceso en Inicio): lista de grupos con cantidad de
  personas y total gastado; "+ Nuevo grupo" abre un diálogo con nombre y participantes.
- **Grupo**: dos pestañas, *Movimientos* (gastos y pagos, del más nuevo al más viejo) y
  *Saldos* (por persona y para quedar a mano). Botones para nuevo gasto y nuevo pago; menú con
  Personas, Renombrar, Compartir PDF y Eliminar grupo.
- **Gasto**: pantalla propia (nuevo y editar, con Eliminar).
- **Pago**: diálogo (nuevo y editar, con Eliminar).

### Tests

Los cálculos (reparto, saldos, transferencias) y las validaciones se portan con sus tests de
Dividir Gastos, en JVM puro. La migración se prueba en `Pixel_7_gratis` instalando la 1.4.1
con datos y actualizando encima.

## 12. Pendiente — diseño responsive (tablet, horizontal y texto grande)

> Anotado el 01/10/2026. **No empezado.** La app está hecha para un teléfono en vertical y
> hoy no se adapta a nada más.

### Cómo está hoy

Todas las pantallas son una sola columna: 157 `fillMaxWidth()` y ni un `widthIn`,
`BoxWithConstraints` o `LazyVerticalGrid` en todo el proyecto. Tampoco hay `WindowSizeClass`
(la dependencia ni está declarada) ni carpetas de recursos por ancho (`res/` solo tiene
`drawable`, `values` y `xml`). El manifiesto no fija orientación, así que el teléfono ya rota
y la app ya se abre en tablet y Chromebook: estirada, no adaptada.

El primer aviso lo dio la Fase 1 por el otro lado, el de las pantallas chicas: con cuatro
filas el bloque Pro del menú no entraba en un teléfono y hubo que hacerlo scrollear.

### Qué se rompe

| Caso | Qué pasa |
|---|---|
| Tablet o teléfono en horizontal | Las tarjetas se estiran a todo el ancho: líneas de texto de punta a punta y botones del Dashboard de medio metro |
| Dashboard (`DashboardScreen.kt`) | Los pares de botones con `weight(1f)` quedan enormes en vez de pasar a una grilla de más columnas |
| Listados (contactos, productos, finanzas) | Una fila por ítem a todo el ancho, con el texto perdido a la izquierda |
| Texto del sistema al 200 % | Sin probar. Donde el alto es fijo o el texto va en una fila con ícono, se corta |
| Diálogos (13 pantallas los usan) | Sin scroll interno: en horizontal el botón de confirmar puede quedar fuera de la pantalla |

### Pasos, del más barato al más caro

**Paso 1 — Ancho máximo del contenido.** Un contenedor en `core/ui/components/` que centre
el contenido y lo limite (`widthIn(max = 600.dp)`), aplicado dentro del `Scaffold` de cada
pantalla. En teléfono no cambia **nada**; en tablet y en horizontal arregla lo peor —el texto
infinito— sin rediseñar una sola pantalla. Es mecánico: un `import` y un wrapper por archivo.

**Paso 2 — Más columnas donde sobra ancho.** Sumar
`androidx.compose.material3:material3-window-size-class`, leer el tamaño una vez y bajarlo
por el árbol. Dashboard en grilla, listados con `LazyVerticalGrid(GridCells.Adaptive(...))`,
formularios con campos de a dos. Acá sí hay decisiones de diseño por pantalla.

**Paso 3 — Navegación adaptativa.** En ancho *expanded*, `NavigationRail` o
`PermanentNavigationDrawer` en vez del `ModalNavigationDrawer` + `NavigationBar` de hoy
(`TallerApp.kt`, `AppDrawer.kt`, `BarraInferior.kt`). Es el cambio más visible y el que más
fácil rompe la navegación que ya funciona: va último y solo si los dos primeros pasos
quedaron firmes.

**Transversal, hacer con el Paso 1**: pasar los diálogos a contenido scrolleable y revisar
la app entera con el texto del sistema al máximo. Es la mitad del problema de accesibilidad
y no depende del tamaño de pantalla.

**Cómo quedó el Paso 1 (01/10/2026).** `core/ui/components/Responsive.kt` con la constante
`ANCHO_MAXIMO_CONTENIDO` (600 dp, el límite de *compact* de Material 3) y el modificador
`Modifier.anchoContenido()`, que es `fillMaxWidth()` + `wrapContentWidth(CenterHorizontally)`
+ `widthIn(max = …)`: limita el contenido y lo centra en el espacio que sobra.

Aplicado al contenedor raíz de las **23 pantallas** (22 con `Scaffold` más
`OnboardingScreen`, que no tiene). Donde la pantalla scrollea va después de
`verticalScroll(...)`, así el área que scrollea sigue ocupando todo el alto y lo que se limita
es el contenido. En un teléfono no cambia nada: la pantalla mide menos que el máximo.

**Diálogos (01/10/2026).** Los cinco `AlertDialog` cuyo cuerpo es un formulario pasaron a
`Column(Modifier.verticalScroll(rememberScrollState()))`: agenda, categorías, cuentas, metas y
la línea a mano de `FacturaFormScreen`. `RecurrentesScreen` y el detalle de factura ya lo
tenían. Falta la revisión con el texto del sistema al 200 %, que necesita emulador.

**Hecho cuando**: en un emulador de tablet en horizontal, el Dashboard, un listado y un
formulario se leen sin líneas que cruzan la pantalla; al rotar no se pierde lo que estaba
escrito en un formulario; y con el texto al 200 % no hay botón ni importe cortado.

### Fuera de alcance

No entra el rediseño de las pantallas ni el patrón de dos paneles (lista + ficha al lado),
que es otra arquitectura de navegación. Tampoco el soporte de ventana flotante o pantalla
partida más allá de que no se rompa. El objetivo es que la app **se vea bien** en grande, no
que tenga una interfaz distinta para tablet.

### Riesgos

1. **Son 23 pantallas a mano.** No hay tests de interfaz, así que la única red es el
   emulador. Por eso el Paso 1 es un wrapper y no un cambio de layout: se puede hacer en
   tanda y revisar de una pasada.
2. **Probar en tablet de verdad (emulador), no solo redimensionando.** El preview de Compose
   no detecta lo que se pierde al rotar, que es estado del ViewModel.
3. **Alcance.** "Responsive" se puede estirar hasta rehacer la app. Lo que paga es el Paso 1
   más los diálogos y el texto grande; el resto es mejora, no arreglo.

---

## 13. Pendiente — fluidez y rendimiento

> Anotado el 01/10/2026. **No empezado.** Hermano de la sección 12: ahí el problema es cómo
> se ve la app en pantallas distintas, acá es cómo responde.

### Cómo está hoy

La base está sana: Kotlin 2.2.10 con el plugin de Compose (strong skipping activado por
defecto), `isMinifyEnabled` y `isShrinkResources` en release, 77 de 79 flujos leídos con
`collectAsStateWithLifecycle` (solo 2 `collectAsState()` pelados) y 23 `stateIn(...)` en los
ViewModels. No hay nada roto a nivel arquitectura.

Lo que falta es lo de abajo: listas que no recicla nadie, cero perfil de arranque y ninguna
medición. Hoy no se sabe cuánto tarda la app en abrir, porque nunca se midió.

### Lo concreto

| Problema | Dónde | Por qué importa |
|---|---|---|
| Listas largas dibujadas enteras | `FinanzasScreen.kt:173` y `:195` recorren ingresos y egresos con `forEach` dentro de un `Column(verticalScroll)`. `ReportesScreen.kt` hace lo mismo | Sin reciclado: con 300 movimientos se componen 300 filas de una. Es el salto de scroll más probable que tiene la app |
| Solo 4 listas son `LazyColumn` | contactos, deudas, facturas y productos. Las demás son `forEach` (32 en total en `features/`) | Las cuatro que importan ya tienen `key = { it.id }`; el resto ni es lazy |
| Sin Baseline Profile | No está `androidx.profileinstaller` ni el perfil | El primer arranque corre interpretado. Es la mejora de arranque más grande por menos código que existe en Android |
| Sin medición | No hay `macrobenchmark`, ni informes del compilador de Compose, ni un número de referencia | Sin medir antes y después, "va más rápido" es una impresión |
| `SimpleDateFormat` / formato de moneda dentro de composables | 2 usos | Reinstancian el formateador en cada recomposición. Barato de arreglar |
| Cero `derivedStateOf` | Todo el proyecto | Cálculos que podrían derivarse se rehacen en cada recomposición. Puntual, no urgente |

### Pasos, del más barato al más caro

**Paso 1 — Pasar a `LazyColumn` las listas que crecen.** Finanzas primero, que es la pantalla
más usada y la que más filas acumula, después Reportes. Con `key` estable, como ya lo hacen
las otras cuatro. Es el único arreglo de esta lista que se nota a ojo desnudo.

**Cómo quedó el Paso 1 (01/10/2026).** `FinanzasScreen` pasó de
`Column(verticalScroll)` con dos `forEach` a un `LazyColumn`. La cabecera —título, tarjeta de
filtros, resumen de tres métricas, botones y la barra de herramientas— quedó dentro de un
`item { }`, porque un `LazyColumn` anidado en un `Column` con scroll no tiene alto definido.
El padding de 16 dp pasó a `contentPadding`, que es lo que corresponde en una lista. Las
claves llevan prefijo (`"ingreso-id"`, `"egreso-id"`) porque ingresos y egresos comparten la
misma lista y los id se repiten entre las dos tablas.

**`ReportesScreen` se revisó y se dejó como está.** Sus `forEach` recorren cosas acotadas: los
negocios del usuario, las categorías con presupuesto y los 12 meses del gráfico. No hay
cientos de filas, así que un `Column` con scroll alcanza y convertirlo era mover una pantalla
grande sin ganancia medible.

**Paso 2 — Baseline Profile.** ✅ **Hecho el 03/10/2026.**

- `androidx.profileinstaller:profileinstaller:1.4.1` en `:app`, para que el perfil se aplique
  también en Android 7 y 8 y mientras Play todavía no mandó el perfil de la nube.
- Módulo `:baselineprofile` (`com.android.test` + plugin `androidx.baselineprofile` 1.4.1,
  compatible con AGP 9.3.3) con `GeneradorPerfilInicio`: arranque, cierre de la guía rápida,
  Movimientos, Reportes y vuelta a Inicio, con `includeInStartupProfile = true`.
- Perfil generado en `app/src/release/generated/baselineProfiles/` (`baseline-prof.txt` y
  `startup-prof.txt`, 22.798 reglas, 1.687 de `com.tallerapp`). **Va al repositorio**: así el
  release se arma con el perfil sin tener que regenerarlo en cada máquina.
- Verificado dentro del APK de release: `assets/dexopt/baseline.prof` y `baseline.profm`.

Para regenerarlo cuando cambie el arranque:

```
ANDROID_SERIAL=<emulador> gradlew :app:generateReleaseBaselineProfile
```

Dos cosas que cuestan un rato si no se saben:

1. Hay que **desinstalar la app del dispositivo** antes. El generador instala una variante
   firmada distinta y si no falla con `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Eso **borra los
   datos** de ese dispositivo: si son datos de prueba que importan, copiarlos antes.
2. `ANDROID_SERIAL` no es opcional con más de un emulador conectado: sin eso intenta instalar
   en todos.

No hizo falta un emulador con root ni una imagen sin Play Store: con API 36 el perfil se
recolecta igual.

**Paso 3 — Medir.** ✅ **Hecho el 03/10/2026.**

`ArranqueBenchmark` vive en `:baselineprofile` (la variante `benchmarkRelease` que arma el
plugin ya viene minificada y no depurable, que es lo que pide Macrobenchmark). 10 iteraciones
por caso, en el emulador `Pixel_7_gratis` (API 36, 4 núcleos):

| Arranque en frío (`timeToInitialDisplayMs`) | Mínimo | Mediana | Máximo |
|---|---|---|---|
| Sin Baseline Profile | 1249,8 | 1317,7 | **3536,2** |
| Con Baseline Profile | 1173,9 | **1260,4** | **1620,3** |

La mediana baja 57 ms (4,4 %). Lo que de verdad cambia es el **peor caso**: de 3,5 s a 1,6 s,
menos de la mitad. Es el arranque de alguien que acaba de instalar, que es justo el que decide
si la app se queda en el teléfono.

En emulador los números sirven para comparar entre sí, no como tiempo real de un teléfono. Por
eso el módulo lleva `androidx.benchmark.suppressErrors = EMULATOR`: medir ahí está mal para
publicar un número, bien para comparar la misma app con y sin perfil en la misma máquina.

```
ANDROID_SERIAL=<emulador> gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
```

**Informes de estabilidad de Compose**, con `gradlew :app:compileReleaseKotlin
-Pcompose.informes=true --rerun` (salen en `app/build/compose_compiler/`):

- **85 de 85 composables restartables son skippable.** Ninguno se recompone de más por una
  firma mal puesta. No hay nada que arreglar acá.
- 56 clases marcadas inestables, casi todas ruido: los `*Dao_Impl` de Room, los ViewModels y
  los `object` globales. Nunca viajan como parámetro de un composable, así que no cuentan.
- Las que sí viajan como estado son `CategoriasState`, `EgresoFormState`, `IngresoFormState`,
  `ReporteMensual`, `Factura` y `Remito`, y todas por lo mismo: tienen campos `List<T>`, que
  para Compose es inestable porque la interfaz podría ser mutable. Como los composables ya son
  skippable igual, **no se tocó nada**: se arregla el día que una medición muestre un problema,
  con un `stabilityConfigurationFile` o con listas inmutables.

**Pendiente del paso**: el scroll de Movimientos. El test `scrollMovimientosConPerfil` está
escrito pero sale sin métricas, porque instalar `benchmarkRelease` borra los datos y la variante
no es depurable, así que no se le puede empujar una base con `run-as`. Hay que cargar
movimientos a mano (o restaurar una copia desde Configuración → Datos) antes de correrlo.

**Paso 4 — Lo puntual.** Sacar los formateadores de las composiciones, `remember` donde hace
falta y `derivedStateOf` donde el cálculo depende de otro estado.

**Hecho cuando**: Finanzas con 300 movimientos cargados scrollea sin tirones en un teléfono
de gama baja, y el arranque en frío tiene un número medido antes y después del Baseline
Profile.

### Fuera de alcance

No entra reescribir ViewModels, ni cambiar Room por otra cosa, ni paginar con `Paging 3`: los
volúmenes de un negocio chico no lo piden y la paginación arrastra la interfaz entera. Si
alguna consulta resulta lenta, se arregla la consulta, no la arquitectura.

### Riesgos

1. **Optimizar sin medir.** El Paso 3 existe para eso. Los Pasos 1 y 2 son los dos únicos que
   se pueden hacer a ciegas sin quedar debiendo una explicación.
2. ~~**`LazyColumn` dentro de un `Column(verticalScroll)` no compila bien de arriba.**~~
   Resuelto en Finanzas el 01/10/2026 moviendo la cabecera a un `item { }`. Vale igual para
   cualquier pantalla que se convierta después.
3. **Alcance.** Perseguir recomposiciones puede consumir días con ganancia cero. El techo de
   esta sección son los Pasos 1 y 2; el resto se decide con los números del Paso 3.
