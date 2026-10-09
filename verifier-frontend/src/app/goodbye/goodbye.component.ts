/*
 * (c) Copyright 2026 Swiss Post Ltd.
 */
import { Component, ChangeDetectionStrategy } from '@angular/core';
import { TranslateModule } from '@ngx-translate/core';
import { PageTitleComponent } from '../shared/components/page-title/page-title.component';

@Component({
    selector: 'ver-goodbye',
    standalone: true,
    imports: [TranslateModule, PageTitleComponent],
    changeDetection: ChangeDetectionStrategy.Eager,
    templateUrl: './goodbye.component.html',
})
export class GoodbyeComponent {}
