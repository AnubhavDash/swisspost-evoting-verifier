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
import { Component, inject, OnInit, ChangeDetectionStrategy } from '@angular/core';
import { TranslateService, TranslatePipe } from '@ngx-translate/core';
import packageInfo from '../../package.json';
import { SessionStorageService } from './shared/services/session-storage.service';
import { combineLatest } from 'rxjs';
import { VerifierMode } from './shared/types/verifier-mode.enum';
import { RouterOutlet } from '@angular/router';
import { NgbDropdownModule } from '@ng-bootstrap/ng-bootstrap';
import { UpperCasePipe } from '@angular/common';
import { StepperItemComponent } from './shared/components/stepper-item/stepper-item.component';

@Component({
    selector: 'ver-root',
    templateUrl: './app.component.html',
    styleUrls: [],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [RouterOutlet, NgbDropdownModule, UpperCasePipe, TranslatePipe, StepperItemComponent],
})
export class AppComponent implements OnInit {
    packageDescription: string = packageInfo.description;
    packageVersion: string = packageInfo.version;
    availableLanguages: readonly string[];
    isDatasetLoaded: boolean = false;
    isVerificationComplete: boolean = false;
    isVerificationReportGenerated: boolean = false;
    isElectionResultReportGenerated: boolean = false;
    verifierMode: VerifierMode;

    readonly translate: TranslateService = inject(TranslateService);
    private readonly sessionStorageService = inject(SessionStorageService);

    constructor() {
        this.translate.addLangs(['en', 'de', 'fr', 'it']);
        this.translate.setFallbackLang('de');
        this.translate.use('de');
        this.availableLanguages = this.translate.getLangs();
    }

    setLanguage(lang: string) {
        this.translate.use(lang);
    }

    ngOnInit(): void {
        combineLatest([
            this.sessionStorageService.datasetLoaded$,
            this.sessionStorageService.verificationCompleted$,
            this.sessionStorageService.verificationReportGenerated$,
            this.sessionStorageService.electionResultReportGenerated$,
        ]).subscribe(
            ([
                datasetLoadedStatus,
                verificationCompletedStatus,
                verificationReportGeneratedStatus,
                electionResultReportGeneratedStatus,
            ]) => {
                this.isDatasetLoaded = datasetLoadedStatus;
                this.verifierMode = this.sessionStorageService.getVerifierMode();
                this.isVerificationComplete = verificationCompletedStatus;
                this.isVerificationReportGenerated = verificationReportGeneratedStatus;
                this.isElectionResultReportGenerated = electionResultReportGeneratedStatus;
            },
        );
    }

    isTallyMode() {
        return this.verifierMode === VerifierMode.TALLY;
    }
}
