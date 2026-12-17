/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { RESTURLCombiner } from '../../core/url-combiner/rest-url-combiner';

export type DSpaceSemanticMode = 'hybrid' | 'semantic' | 'lexical';

export interface SemanticSearchHit {
  uniqueId: string;
  handle: string;
  title: string;
  semanticScore: number | null;
  lexicalScore: number | null;
  semanticRank: number | null;
  lexicalRank: number | null;
  rrfScore: number;
}

export interface SemanticSearchResponse {
  query: string;
  mode: DSpaceSemanticMode;
  page: number;
  size: number;
  results: SemanticSearchHit[];
}

@Injectable({ providedIn: 'root' })
export class SemanticSearchDataService {
  constructor(private http: HttpClient) {}

  public search(
    query: string,
    mode: DSpaceSemanticMode = 'hybrid',
    page = 0,
    size = 10
  ): Observable<SemanticSearchResponse> {
    const url = new RESTURLCombiner('/discover/semantic').toString();
    const params = new HttpParams()
      .set('query', query)
      .set('mode', mode)
      .set('page', page.toString())
      .set('size', size.toString());

    return this.http.get<SemanticSearchResponse>(url, { params });
  }
}
