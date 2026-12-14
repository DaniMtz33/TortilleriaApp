/**
 * A qué teléfonos se despierta por cada cambio (RF-28, RF-52). El texto lo arma la app, que lee
 * el documento con sus propios permisos; aquí solo se evita molestar a quien no le toca.
 */
export type Quien = { uid: string; rol: 'dueno' | 'encargado' | 'repartidor' | 'tienda'; tienda?: string };

type Datos = Record<string, unknown>;

export function leToca(coleccion: string, datos: Datos, nuevo: boolean, q: Quien): boolean {
  const suTienda = q.rol === 'tienda' && q.tienda !== undefined && q.tienda === datos.storeId;
  switch (coleccion) {
    case 'deliveries':
      if (nuevo) return suTienda;
      return (q.rol === 'dueno' || q.rol === 'repartidor') && datos.estadoConfirmacion === 'con_diferencia';
    case 'loads':
      return q.rol === 'repartidor' || (q.rol === 'encargado' && !nuevo);
    case 'changeRequests':
      if (q.rol === 'dueno') return nuevo;
      return !nuevo && (q.rol === 'encargado' || q.uid === datos.userId);
    case 'routes':
      return q.rol === 'encargado' && nuevo;
    case 'cashCuts':
      return q.rol === 'dueno' && nuevo;
    case 'payments':
      if (q.rol === 'dueno') return nuevo && datos.estado === 'por_verificar';
      return !nuevo && (suTienda || (q.rol === 'repartidor' && q.uid === datos.registradoPor));
    case 'orders':
      if (q.rol === 'tienda') return suTienda && !nuevo;
      return true;
    case 'shifts':
      return q.rol === 'dueno';
    case 'molinoEvents':
      return nuevo && (q.rol !== 'tienda' || q.tienda === datos.clienteId);
    default:
      return false;
  }
}
