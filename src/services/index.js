import { demoService } from './demo';
import { apiService } from './api';
export const isDemo = import.meta.env.VITE_DATA_MODE !== 'api';
export const service = isDemo ? demoService : apiService;
