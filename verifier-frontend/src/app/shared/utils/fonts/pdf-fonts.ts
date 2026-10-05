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
import { jsPDF } from 'jspdf';
import { ROBOTO_REGULAR_BASE64 } from './roboto-regular.font';
import { ROBOTO_BOLD_BASE64 } from './roboto-bold.font';
import { ROBOTO_ITALIC_BASE64 } from './roboto-italic.font';
import { ROBOTO_BOLD_ITALIC_BASE64 } from './roboto-bold-italic.font';

export const PDF_FONT_NAME = 'Roboto';

// All styles must be registered: jsPDF silently falls back to a standard font when a style is missing.
const PDF_FONTS = [
    { fileName: 'Roboto-Regular.ttf', style: 'normal', base64: ROBOTO_REGULAR_BASE64 },
    { fileName: 'Roboto-Bold.ttf', style: 'bold', base64: ROBOTO_BOLD_BASE64 },
    { fileName: 'Roboto-Italic.ttf', style: 'italic', base64: ROBOTO_ITALIC_BASE64 },
    { fileName: 'Roboto-BoldItalic.ttf', style: 'bolditalic', base64: ROBOTO_BOLD_ITALIC_BASE64 },
];

/**
 * Registers the embedded Unicode font and selects it as the document font.
 *
 * The standard PDF fonts are limited to the WinAnsi encoding, which cannot represent Latin Extended
 * characters such as 'ă' or 'ű' occurring in candidate, list and question texts.
 */
export function applyUnicodeFont(doc: jsPDF): void {
    for (const font of PDF_FONTS) {
        doc.addFileToVFS(font.fileName, font.base64);
        doc.addFont(font.fileName, PDF_FONT_NAME, font.style);
    }
    doc.setFont(PDF_FONT_NAME, 'normal');
}
