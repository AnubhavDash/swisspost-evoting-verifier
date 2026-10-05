/*
 * (c) Copyright 2026 Swiss Post Ltd.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { VerifierMode } from '../shared/types/verifier-mode.enum';

@Injectable()
export class VerifyService {
    private readonly VERIFICATIONS_API = `${environment.appUrl}/api/verifications`;
    private readonly http: HttpClient = inject(HttpClient);

    httpOptions = {
        headers: new HttpHeaders({
            Authorization: environment.authorizationHeaderValue,
        }),
    };

    getVerifications(verifierMode: VerifierMode): Observable<any> {
        return this.http.get<any>(
            `${this.VERIFICATIONS_API}?mode=${verifierMode}`,
            this.httpOptions,
        );
    }

    processVerifications(runOptions: string): Observable<Object> {
        return this.http.post(
            `${this.VERIFICATIONS_API}?runOptions=${runOptions}`,
            null,
            this.httpOptions,
        );
    }

    resetVerifications(): Observable<Object> {
        return this.http.post(`${this.VERIFICATIONS_API}/reset`, null, this.httpOptions);
    }
}
