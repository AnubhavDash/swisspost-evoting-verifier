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
import { Component, Input, ChangeDetectionStrategy } from '@angular/core';
import { KeyValuePipe, NgClass, SlicePipe } from '@angular/common';
import { LocalizePipe } from '../../pipes/localize.pipe';
import { VerificationDefinition } from '../../types/verification-definition';
import { TranslatePipe } from '@ngx-translate/core';
import { NgbCollapseModule } from '@ng-bootstrap/ng-bootstrap';
import {
    errorStack,
    isDefault,
    isError,
    isNotOK,
    isOK,
    isRunning,
    showErrorStack,
} from '../../utils/verification-utils';

@Component({
    templateUrl: 'verification-details.component.html',
    selector: 'ver-verification-details',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [KeyValuePipe, LocalizePipe, SlicePipe, TranslatePipe, NgClass, NgbCollapseModule],
})
export class VerificationDetailsComponent {
    @Input() verifications: Record<string, VerificationDefinition>;
    @Input() isReportDisplay: boolean;

    collapsedStates: boolean[] = [];

    protected readonly isError = isError;
    protected readonly isNotOK = isNotOK;
    protected readonly showErrorStack = showErrorStack;
    protected readonly isOK = isOK;
    protected readonly isRunning = isRunning;
    protected readonly isDefault = isDefault;
    protected readonly errorStack = errorStack;

    toggleCollapse(index: number) {
        this.collapsedStates[index] = !this.collapsedStates[index];
    }
}
