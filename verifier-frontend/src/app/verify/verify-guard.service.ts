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
import { CanActivate, Router } from '@angular/router';
import { SessionStorageService } from '../shared/services/session-storage.service';

@Injectable({
    providedIn: 'root',
})
export class VerifyGuard implements CanActivate {
    private readonly router: Router = inject(Router);
    private readonly sessionStorageService = inject(SessionStorageService);

    canActivate(): boolean {
        if (
            this.sessionStorageService.getVerifierMode() &&
            this.sessionStorageService.getConfiguration()
        ) {
            return true;
        } else {
            this.router.navigate(['/dataset']);
            return false;
        }
    }
}
