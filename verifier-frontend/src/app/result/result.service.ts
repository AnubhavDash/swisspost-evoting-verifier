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
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { BallotBoxResults } from 'e-voting-libraries-ui-kit';

@Injectable()
export class ResultService {
    private readonly RESULT_API = `${environment.appUrl}/api/electioneventresult`;
    private readonly http: HttpClient = inject(HttpClient);

    getElectionEventResult(): Observable<BallotBoxResults[]> {
        return this.http.get<BallotBoxResults[]>(`${this.RESULT_API}`);
    }
}
