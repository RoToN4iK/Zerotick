import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface Meta {
  name: string;
  version: string;
}

@Injectable({ providedIn: 'root' })
export class MetaService {
  private readonly http = inject(HttpClient);

  getMeta(): Observable<Meta> {
    return this.http.get<Meta>('/api/meta');
  }
}
