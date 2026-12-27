export type Role = 'BUYER' | 'SELLER' | 'ADMIN';

export interface User {
  id: number;
  email: string;
  displayName: string;
  role: Role;
  alias: string;
}
