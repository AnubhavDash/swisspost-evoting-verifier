/*
 * (c) Copyright 2026 Swiss Post Ltd.
 */
import {Component} from '@angular/core';
import {TranslateModule} from '@ngx-translate/core';
import {PageTitleComponent} from '../shared/components/page-title/page-title.component';

@Component({
	selector: 'ver-goodbye',
	standalone: true,
  imports: [TranslateModule, PageTitleComponent],
	templateUrl: './goodbye.component.html',
})
export class GoodbyeComponent {
}
