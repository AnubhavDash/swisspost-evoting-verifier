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
import { ApplicationConfig, importProvidersFrom, LOCALE_ID } from '@angular/core';
import { provideRouter, Routes } from '@angular/router';
import { provideHttpClient, withInterceptorsFromDi, withXhr } from '@angular/common/http';
import { TranslateModule } from '@ngx-translate/core';
import { provideTranslateHttpLoader } from '@ngx-translate/http-loader';
import { TranslateTextPipe } from 'e-voting-libraries-ui-kit';

import { DatasetComponent } from './dataset/dataset.component';
import { VerifyComponent } from './verify/verify.component';
import { VerifyGuard } from './verify/verify-guard.service';
import { ReportComponent } from './report/report.component';
import { ReportGuard } from './report/report-guard.service';
import { ResultComponent } from './result/result.component';
import { ResultGuard } from './result/result-guard.service';
import { DatasetService } from './dataset/dataset.service';
import { VerifyService } from './verify/verify.service';
import { ResultService } from './result/result.service';
import { GoodbyeComponent } from './goodbye/goodbye.component';
import { GoodbyeGuard } from './goodbye/goodbye-guard.service';

const routes: Routes = [
    { path: 'load-dataset', component: DatasetComponent },
    { path: 'verify', component: VerifyComponent, canActivate: [VerifyGuard] },
    { path: 'export-report', component: ReportComponent, canActivate: [ReportGuard] },
    { path: 'export-result', component: ResultComponent, canActivate: [ResultGuard] },
    { path: 'goodbye-page', component: GoodbyeComponent, canActivate: [GoodbyeGuard] },
    { path: '**', redirectTo: 'load-dataset' },
];

export const appConfig: ApplicationConfig = {
    providers: [
        { provide: LOCALE_ID, useValue: 'EN' },
        provideRouter(routes),
        provideHttpClient(withXhr(), withInterceptorsFromDi()),
        importProvidersFrom(TranslateModule.forRoot()),
        provideTranslateHttpLoader({
            prefix: './assets/i18n/',
            suffix: '.json',
        }),
        TranslateTextPipe,
        DatasetService,
        VerifyService,
        ResultService,
    ],
};
