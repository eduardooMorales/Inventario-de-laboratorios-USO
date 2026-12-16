import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { service } from './services';

const InventoryContext = createContext(null);
export const useInventory = () => useContext(InventoryContext);
export function InventoryProvider({ children }) {
  const [user, setUser] = useState(null);
  const [sessionReady, setSessionReady] = useState(false);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [notice, setNotice] = useState('');
  useEffect(() => {
    function expire() {
      setUser(null);
      setData(null);
      setLoading(false);
      setError('Tu sesión terminó. Inicia sesión nuevamente.');
    }
    window.addEventListener('inventario:session-expired', expire);
    return () => window.removeEventListener('inventario:session-expired', expire);
  }, []);
  const reload = useCallback(async () => {
    setLoading(true); setError('');
    try { setData(await service.snapshot()); }
    catch (e) { setError(e.message); }
    finally { setLoading(false); }
  }, []);
  useEffect(() => { let active = true; service.session().then(u => { if (active) setUser(u); }).catch(e => { if (active) setError(e.message); }).finally(() => { if (active) setSessionReady(true); }); return () => { active = false; }; }, []);
  useEffect(() => { if (user) reload(); else setData(null); }, [user, reload]);
  useEffect(() => { if (!notice) return; const timer = setTimeout(() => setNotice(''), 6000); return () => clearTimeout(timer); }, [notice]);
  return <InventoryContext.Provider value={{ user, setUser, sessionReady, data, error, loading, reload, notice, setNotice }}>{children}</InventoryContext.Provider>;
}
