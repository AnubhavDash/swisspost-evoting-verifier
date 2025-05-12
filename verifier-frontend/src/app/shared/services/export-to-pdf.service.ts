/*
 * (c) Copyright 2025 Swiss Post Ltd.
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
import * as html2pdf from 'html2pdf.js';
import {Injectable} from "@angular/core";
import {formatDate} from "@angular/common";

@Injectable({
	providedIn: 'root',
})
export class ExportToPdfService {

  export(element: HTMLElement, pdfFilenamePrefix: string, callback: Function, avoidBreak?: boolean): void {
    const formattedDate = formatDate(new Date(), 'YYYYMMdd_HHmm', 'en');
    const pdfFilename = `${pdfFilenamePrefix}-${formattedDate}`;
    html2pdf()
      .from(element)
      .set({
        margin: [10, 5],
        image: {type: 'jpeg', quality: 0.98},
        html2canvas: {scale: 4},
        pagebreak: {
          before: ['.html2pdf-break-page'],
          mode: avoidBreak ?  ['avoid-all', 'css', 'legacy'] : ['css', 'legacy']
        },
        jsPDF: {unit: 'mm', format: 'a4', orientation: 'landscape'}
      })
      .toPdf()
      .get('pdf')
      .then(function (pdf) {
        const total = pdf.internal.getNumberOfPages();
        for (let i = 1; i <= total; i++) {
          pdf.setPage(i);
          pdf.setFontSize(10);
          pdf.setTextColor(90);
          pdf.text(`${pdfFilename}`, 5, pdf.internal.pageSize.getHeight() - 5);
          pdf.text(`${i}/${total}`, pdf.internal.pageSize.getWidth() - 10, pdf.internal.pageSize.getHeight() - 5);
        }
        callback();
      })
      .save(pdfFilename);
  }

}
