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
import { jsPDF } from 'jspdf';
import {
    BallotBoxResults,
    ElectionInformation,
    ElectionTexts,
    ElectionTypeSummary,
    getCandidateResult,
    getCandidateText,
    getListAdditionalVotesResult,
    getListCandidateVotesResult,
    getListPartyVotesResult,
    getUniqueCandidateIdentifications,
    isElectionTexts,
    isStandardBallot,
    isVariantBallot,
    isVoteTexts,
    TranslatableText,
    TranslateTextPipe,
} from 'e-voting-libraries-ui-kit';
import { TranslateService } from '@ngx-translate/core';
import { DatasetConfiguration } from '../types/dataset-configuration';
import packageJson from '../../../../package.json';
import { VerifierMode } from '../types/verifier-mode.enum';
import { VerificationDefinition } from '../types/verification-definition';
import { VerificationReport } from '../types/verification-report';
import { COLORS, FONT_SIZES, LINE_HEIGHTS, MARGINS, PDFUtils } from '../utils/pdf-utils';
import { PDFConfig } from '../types/pdf-config';
import { errorStack, isError, isNotOK, isOK } from '../utils/verification-utils';

@Injectable({
    providedIn: 'root',
})
export class ExportToPdfService {
    private readonly translateService = inject(TranslateService);
    private readonly translatableTextPipe: TranslateTextPipe = inject(TranslateTextPipe);

    exportVerificationReport(
        pdfFilenamePrefix: string,
        verificationReport: VerificationReport,
        callback: Function,
    ): void {
        // Initialize PDF configuration
        const config = PDFUtils.initializePDF(
            this.translateService.instant('report.document.title'),
        );

        // Add sections
        this.addReportOverallInformationSection(config, verificationReport);
        this.addVerificationResultsSection(config, verificationReport.verifications);
        this.addSignatureSection(config, 'report.document.sections.verificationConfirmation');

        // Finalize the document
        const filename = PDFUtils.generateFilename(pdfFilenamePrefix);
        this.finalizeDocument(config, filename, callback);
    }

    exportElectionResult(
        pdfFilenamePrefix: string,
        datasetConfiguration: DatasetConfiguration,
        results: BallotBoxResults[],
        callback: Function,
    ): void {
        // Initialize PDF configuration
        const config = PDFUtils.initializePDF(
            this.translateService.instant('result.document.title'),
        );

        // Add sections
        this.addResultOverallInformationSection(config, datasetConfiguration);
        this.addBallotBoxResults(config, results);
        this.addSignatureSection(config, 'result.resultConfirmation');

        // Finalize the document
        const filename = PDFUtils.generateFilename(pdfFilenamePrefix);
        this.finalizeDocument(config, filename, callback);
    }

    private addReportOverallInformationSection(
        config: PDFConfig,
        verificationReport: VerificationReport,
    ): void {
        PDFUtils.createSectionHeader(
            config,
            this.translateService.instant('report.document.sections.overallInformation'),
        );

        const tableOptions = {
            columnStyles: {
                0: { cellWidth: 60 },
                1: { cellWidth: 'auto' },
            },
        };
        this.addDatasetInformation(config, tableOptions, verificationReport);
        this.addCertificateAuthenticity(config, tableOptions, verificationReport.configuration);
        this.addConfigurationCorrectness(config, tableOptions, verificationReport.configuration);
        this.addVerificationOverview(config, tableOptions, verificationReport);
    }

    private addSectionData(data: any, label: string, value: string | number) {
        data.push([this.translateService.instant(label), value]);
    }

    private addDatasetInformation(
        config: PDFConfig,
        tableOptions: any,
        verificationReport: VerificationReport,
    ): void {
        const data = [];
        this.addSectionData(
            data,
            'datasetInformation.verificationInput.applicationVersion',
            this.translateService.instant(
                'datasetInformation.verificationInput.applicationVersionValue',
                { appVersion: packageJson.version },
            ),
        );
        this.addSectionData(
            data,
            'datasetInformation.verificationInput.executionStart',
            verificationReport.startDate,
        );
        this.addSectionData(
            data,
            'datasetInformation.verificationInput.executionEnd',
            verificationReport.endDate,
        );
        this.addSectionData(
            data,
            'datasetInformation.verificationInput.electionEventId',
            verificationReport.configuration.context.electionEventId,
        );
        this.addSectionData(
            data,
            'datasetInformation.verificationInput.contextInputHash',
            verificationReport.configuration.context.hash,
        );
        if (verificationReport.verifierMode === VerifierMode.TALLY) {
            this.addSectionData(
                data,
                'datasetInformation.verificationInput.tallyInputHash',
                verificationReport.configuration.tally.hash,
            );
            this.addSectionData(
                data,
                'datasetInformation.verificationInput.eCH0222Hash',
                verificationReport.configuration.tally.eCH0222Hash,
            );
        }
        this.addSectionData(
            data,
            'datasetInformation.verificationInput.executedVerification',
            'Verify ' + verificationReport.verifierMode,
        );

        PDFUtils.createTable(
            config,
            [
                {
                    content: this.translateService.instant(
                        'datasetInformation.verificationInput.title',
                    ),
                    colSpan: 2,
                },
            ],
            data,
            tableOptions,
        );
    }

    private addCertificateAuthenticity(
        config: PDFConfig,
        tableOptions: any,
        configuration: DatasetConfiguration,
    ): void {
        config.y += LINE_HEIGHTS.SECTION;
        const data = [
            [
                {
                    content: this.translateService.instant(
                        'datasetInformation.certificateAuthenticity.protocolParticipant',
                    ),
                    styles: { fontStyle: 'italic' },
                },
                {
                    content: this.translateService.instant(
                        'datasetInformation.certificateAuthenticity.certificateFingerprint',
                    ),
                    styles: { fontStyle: 'italic' },
                },
            ],
        ];

        const fingerprintsKeys: string[] = [
            'canton',
            'sdm_config',
            'sdm_tally',
            'control_component_1',
            'control_component_2',
            'control_component_3',
            'control_component_4',
        ];
        for (const key of fingerprintsKeys) {
            this.addSectionData(
                data,
                'datasetInformation.certificateAuthenticity.participantsKey.' + key,
                configuration.context.aliasesToFingerprints[key],
            );
        }

        PDFUtils.createTable(
            config,
            [
                {
                    content: this.translateService.instant(
                        'datasetInformation.certificateAuthenticity.title',
                    ),
                    colSpan: 2,
                },
            ],
            data,
            tableOptions,
        );
    }

    private addConfigurationCorrectness(
        config: PDFConfig,
        tableOptions: any,
        configuration: DatasetConfiguration,
    ): void {
        config.y += LINE_HEIGHTS.SECTION;
        const data = [];
        this.addSectionData(
            data,
            'datasetInformation.configurationCorrectness.electionEventName',
            configuration.context.electionEventName,
        );
        this.addSectionData(
            data,
            'datasetInformation.configurationCorrectness.electionEventSeed',
            configuration.context.electionEventSeed,
        );
        this.addSectionData(
            data,
            'datasetInformation.configurationCorrectness.electionEventDate',
            configuration.context.electionEventDate,
        );
        this.addSectionData(
            data,
            'datasetInformation.configurationCorrectness.numberOfElections',
            configuration.context.numberOfElections,
        );
        this.addSectionData(
            data,
            'datasetInformation.configurationCorrectness.numberOfVotes',
            configuration.context.numberOfVotes,
        );
        this.addSectionData(
            data,
            'datasetInformation.configurationCorrectness.numberOfBallots',
            configuration.context.numberOfBallots,
        );
        this.addSectionData(
            data,
            'datasetInformation.configurationCorrectness.numberOfNonTestBallotBoxes',
            configuration.context.numberOfNonTestBallotBoxes,
        );
        this.addSectionData(
            data,
            'datasetInformation.configurationCorrectness.numberOfTestBallotBoxes',
            configuration.context.numberOfTestBallotBoxes,
        );
        this.addSectionData(
            data,
            'datasetInformation.configurationCorrectness.totalNumberOfAuthorizedNonTestVoters',
            configuration.context.totalNumberOfAuthorizedNonTestVoters,
        );
        this.addSectionData(
            data,
            'datasetInformation.configurationCorrectness.totalNumberOfTestVoters',
            configuration.context.totalNumberOfTestVoters,
        );

        PDFUtils.createTable(
            config,
            [
                {
                    content: this.translateService.instant(
                        'datasetInformation.configurationCorrectness.title',
                    ),
                    colSpan: 2,
                },
            ],
            data,
            tableOptions,
        );
    }

    private addVerificationOverview(
        config: PDFConfig,
        tableOptions: any,
        verificationReport: VerificationReport,
    ): void {
        config.y += LINE_HEIGHTS.SECTION;
        const data = [];
        this.addSectionData(
            data,
            'datasetInformation.verificationOverview.totalNumberOfRelevantVerifications',
            Object.keys(verificationReport.verifications).length,
        );
        this.addSectionData(
            data,
            'datasetInformation.verificationOverview.numberOfSuccessfulVerifications',
            verificationReport.statusCounterOK,
        );
        this.addSectionData(
            data,
            'datasetInformation.verificationOverview.numberOfFailedVerifications',
            verificationReport.statusCounterNOK,
        );
        this.addSectionData(
            data,
            'datasetInformation.verificationOverview.numberOfErrorVerifications',
            verificationReport.statusCounterERROR,
        );

        PDFUtils.createTable(
            config,
            [
                {
                    content: this.translateService.instant(
                        'datasetInformation.verificationOverview.title',
                    ),
                    colSpan: 2,
                },
            ],
            data,
            tableOptions,
        );
    }

    private addVerificationResultsSection(
        config: PDFConfig,
        verifications: Record<string, VerificationDefinition>,
    ): void {
        config.doc.addPage('a4', 'landscape');
        config.y = MARGINS.TOP; // Reset y position for new page
        PDFUtils.createSectionHeader(
            config,
            this.translateService.instant('report.document.sections.verificationResults'),
        );

        const data = [];
        for (const [key, verification] of Object.entries(verifications)) {
            data.push(this.getVerificationResultLine(key, verifications));

            // Add error or warning messages if needed
            if (isNotOK(key, verifications) || isError(key, verifications)) {
                data.push([
                    {
                        content: '',
                        styles: {
                            fillColor: isNotOK(key, verifications)
                                ? COLORS.WARNING_FILL
                                : COLORS.ERROR_FILL,
                        },
                    },
                    {
                        content: this.getVerificationMessage(key, verification, verifications),
                        colSpan: 5,
                        styles: {
                            fillColor: isNotOK(key, verifications)
                                ? COLORS.WARNING_FILL
                                : COLORS.ERROR_FILL,
                        },
                    },
                ]);
            }
        }

        const headers = [
            '',
            this.translateService.instant('verificationDetails.header.phase'),
            this.translateService.instant('verificationDetails.header.id'),
            this.translateService.instant('verificationDetails.header.name'),
            this.translateService.instant('verificationDetails.header.category'),
            this.translateService.instant('verificationDetails.header.description'),
        ];

        const tableOptions = {
            styles: {
                cellPadding: 2,
                cellWidth: 'wrap',
                overflow: 'linebreak',
            },
            columnStyles: {
                0: { cellWidth: 10 },
                1: { cellWidth: 15 },
                2: { cellWidth: 15 },
                3: { cellWidth: 'auto' },
                4: { cellWidth: 'auto' },
                5: { cellWidth: 'auto' },
            },
        };

        PDFUtils.createTable(config, headers, data, tableOptions);
    }

    private getVerificationResultLine(
        key: string,
        verifications: Record<string, VerificationDefinition>,
    ): any[] {
        const verification = verifications[key];
        const verificationStatus = this.getVerificationStatus(key, verifications);
        return [
            {
                content: verificationStatus.status,
                styles: {
                    halign: 'center',
                    ...verificationStatus.text,
                    ...verificationStatus.fill,
                },
            },
            {
                content: verification.block[0].toUpperCase() + verification.block.slice(1),
                styles: { ...verificationStatus.fill },
            },
            {
                content: verification.verificationId,
                styles: { ...verificationStatus.fill },
            },
            {
                content: verification.name,
                styles: { ...verificationStatus.fill },
            },
            {
                content: verification.category,
                styles: { ...verificationStatus.fill },
            },
            {
                content: verification.description?.['EN'] ?? '',
                styles: { ...verificationStatus.fill },
            },
        ];
    }

    private getVerificationStatus(
        key: string,
        verifications: Record<string, VerificationDefinition>,
    ) {
        if (isOK(key, verifications)) {
            return {
                status: 'OK',
                text: { textColor: COLORS.SUCCESS_TEXT },
                fill: {},
            };
        }
        if (isNotOK(key, verifications)) {
            return {
                status: 'KO',
                text: { textColor: COLORS.WARNING_TEXT },
                fill: { fillColor: COLORS.WARNING_FILL },
            };
        }
        if (isError(key, verifications)) {
            return {
                status: 'X',
                text: { textColor: COLORS.ERROR_TEXT },
                fill: { fillColor: COLORS.ERROR_FILL },
            };
        }
    }

    private getVerificationMessage(
        key: string,
        verification: VerificationDefinition,
        verifications: Record<string, VerificationDefinition>,
    ): string {
        const message = verification.message?.['EN'] ?? '';
        const stack = verification.errorStack ? errorStack(key, verifications).join('\n') : '';

        let fullMessage = message;
        if (stack) {
            fullMessage += '\nStacktrace:\n' + stack;
        }

        return fullMessage;
    }

    private addResultOverallInformationSection(
        config: PDFConfig,
        configuration: DatasetConfiguration,
    ): void {
        PDFUtils.createSectionHeader(
            config,
            this.translateService.instant('result.document.overallInformation'),
        );

        const data = [];
        this.addSectionData(
            data,
            'datasetInformation.electionEventInfo.applicationVersion',
            this.translateService.instant(
                'datasetInformation.electionEventInfo.applicationVersionValue',
                { appVersion: packageJson.version },
            ),
        );
        this.addSectionData(
            data,
            'datasetInformation.electionEventInfo.electionEventId',
            configuration.context.electionEventId,
        );
        this.addSectionData(
            data,
            'datasetInformation.electionEventInfo.eCH0222Hash',
            configuration.tally.eCH0222Hash,
        );

        this.addSectionData(
            data,
            'datasetInformation.electionEventInfo.electionEventName',
            configuration.context.electionEventName,
        );
        this.addSectionData(
            data,
            'datasetInformation.electionEventInfo.electionEventSeed',
            configuration.context.electionEventSeed,
        );
        this.addSectionData(
            data,
            'datasetInformation.electionEventInfo.electionEventDate',
            configuration.context.electionEventDate,
        );

        PDFUtils.createTable(
            config,
            [
                {
                    content: this.translateService.instant(
                        'datasetInformation.electionEventInfo.title',
                    ),
                    colSpan: 2,
                },
            ],
            data,
            {
                columnStyles: {
                    0: { cellWidth: 60 },
                    1: { cellWidth: 'auto' },
                },
            },
        );
    }

    private addBallotBoxResults(config: PDFConfig, results: BallotBoxResults[]): void {
        config.doc.addPage('a4', 'portrait'); // Reset to portrait for final section
        config.y = MARGINS.TOP; // Reset y position for new page

        for (const ballotBoxResults of results) {
            PDFUtils.createSectionHeader(config, ballotBoxResults.description);

            const voteText = `${this.translateService.instant('result.document.label.confirmedVotes')} / ${this.translateService.instant('result.document.label.eligibleVoters')}`;
            const voteValue = `${ballotBoxResults.numberOfVotes} / ${ballotBoxResults.numberOfEligibleVoters}`;
            PDFUtils.createRoundedBox(config, voteText, voteValue, config.x, true);

            for (const item of this.getSortedCombinedTexts(ballotBoxResults)) {
                if (isVoteTexts(item)) {
                    this.processVoteTexts(config, item, ballotBoxResults);
                }
                if (isElectionTexts(item)) {
                    this.processElectionTexts(config, item, ballotBoxResults);
                }
            }

            // add page if not last ballot box
            if (ballotBoxResults !== results.at(-1)) {
                config.doc.addPage();
                config.y = MARGINS.TOP; // Reset y position for new page
            }
        }
    }

    private getSortedCombinedTexts(ballotBoxResults: BallotBoxResults): any[] {
        return [
            ...(ballotBoxResults.voteTexts ?? []),
            ...(ballotBoxResults.electionTexts ?? []),
        ].sort((a, b) => {
            const posA = isVoteTexts(a) ? a.votePosition : a.electionGroupPosition;
            const posB = isVoteTexts(b) ? b.votePosition : b.electionGroupPosition;
            return posA - posB;
        });
    }

    private processVoteTexts(
        config: PDFConfig,
        voteTexts: any,
        ballotBoxResults: BallotBoxResults,
    ): void {
        PDFUtils.createSubSectionHeader(
            config,
            this.translatableTextPipe.transform(voteTexts.voteDescription),
        );

        // Sort ballots by ballotPosition
        const ballots = [...voteTexts.ballots].sort((a, b) => a.ballotPosition - b.ballotPosition);

        ballots.forEach((ballot, i) => {
            if (isStandardBallot(ballot)) {
                this.processStandardBallot(config, ballot, ballotBoxResults);
            } else if (isVariantBallot(ballot)) {
                this.processVariantBallot(config, ballot, ballotBoxResults);
            }
            if (i < ballots.length - 1) {
                PDFUtils.addSeparatorLine(config);
            }
        });

        config.y += LINE_HEIGHTS.SUBSECTION;
    }

    private processStandardBallot(
        config: PDFConfig,
        ballot: any,
        ballotBoxResults: BallotBoxResults,
    ): void {
        PDFUtils.createTextSection(
            config,
            `${ballot.questionNumber}. ${this.translatableTextPipe.transform(ballot.ballotQuestion.question)}`,
        );

        ballot.answers.forEach(
            (answer: { answerIdentification: any; answerInformation: TranslatableText }) => {
                const key = `${ballot.questionIdentification}|${answer.answerIdentification}`;
                const result = ballotBoxResults.votesResults[key] ?? 0;
                PDFUtils.createSmallTextSection(
                    config,
                    `[ ${result} ] ${this.translatableTextPipe.transform(answer.answerInformation)}`,
                );
            },
        );
    }

    private processVariantBallot(
        config: PDFConfig,
        ballot: any,
        ballotBoxResults: BallotBoxResults,
    ): void {
        const questions = [
            ...(ballot.standardQuestions ?? []),
            ...(ballot.tieBreakQuestions ?? []),
        ].sort((a, b) => a.questionPosition - b.questionPosition);

        questions.forEach((question, i) => {
            PDFUtils.createTextSection(
                config,
                `${question.questionNumber}. ${this.translatableTextPipe.transform(question.ballotQuestion.question)}`,
            );

            question.answers.forEach(answer => {
                const key = `${question.questionIdentification}|${answer.answerIdentification}`;
                const result = ballotBoxResults.votesResults[key] ?? 0;
                PDFUtils.createSmallTextSection(
                    config,
                    `[ ${result} ] ${this.translatableTextPipe.transform(answer.answerInformation)}`,
                );
            });

            if (i < questions.length - 1) {
                PDFUtils.addSeparatorLine(config);
            }
        });
    }

    private processElectionTexts(
        config: PDFConfig,
        electionTexts: ElectionTexts,
        ballotBoxResults: BallotBoxResults,
    ): void {
        const sortedElectionInformation = [...electionTexts.electionsInformation].sort(
            (a, b) => a.election.electionPosition - b.election.electionPosition,
        );

        sortedElectionInformation.forEach(electionInformation => {
            PDFUtils.createSubSectionHeader(
                config,
                this.translatableTextPipe.transform(
                    electionInformation.election.electionDescription,
                ),
            );

            if (
                electionInformation.lists?.length &&
                electionInformation.election.typeOfElection === ElectionTypeSummary.Proportional
            ) {
                this.processElectionLists(config, electionInformation, ballotBoxResults);
            } else {
                this.processElectionCandidates(config, electionInformation, ballotBoxResults);
            }
            config.y += LINE_HEIGHTS.SUBSECTION;
        });
    }

    private processElectionLists(
        config: PDFConfig,
        electionInformation: any,
        ballotBoxResults: BallotBoxResults,
    ): void {
        electionInformation.lists.forEach((list, i) => {
            PDFUtils.createTextSection(
                config,
                this.translatableTextPipe.transform(list.listDescription),
            );

            this.addVotesData(config, electionInformation, list, ballotBoxResults);
            this.addCandidatesTable(
                config,
                electionInformation,
                getUniqueCandidateIdentifications(list),
                ballotBoxResults,
            );

            // Add separator line if not the last list
            if (i < electionInformation.lists.length - 1) {
                PDFUtils.addSeparatorLine(config);
            }
        });
    }

    private addVotesData(
        config: PDFConfig,
        electionInformation: any,
        list: any,
        ballotBoxResults: BallotBoxResults,
    ): void {
        // Gather votes data
        const partyVotes = getListPartyVotesResult(
            electionInformation.election.electionIdentification,
            list,
            ballotBoxResults.electionsResults,
        );
        const candidateVotes = getListCandidateVotesResult(
            electionInformation.election.electionIdentification,
            list,
            ballotBoxResults.electionsResults,
        );
        const additionalVotes = getListAdditionalVotesResult(
            electionInformation.election.electionIdentification,
            list.listIdentification,
            ballotBoxResults.electionsResults,
        );

        // Prepare the votes data for display
        const votesData = [
            `[ ${partyVotes} ] ${this.translateService.instant('result.document.label.partyVotes')}`,
            `[ ${candidateVotes} ] ${this.translateService.instant('result.document.label.candidateVotes')}`,
            `[ ${additionalVotes} ] ${this.translateService.instant('result.document.label.additionalVotes')}`,
        ];

        // Display the votes data
        config.doc.setFontSize(FONT_SIZES.SMALL);
        for (const voteData of votesData) {
            PDFUtils.createSmallTextSection(config, voteData);
        }

        // Add space for the next element
        config.y += LINE_HEIGHTS.SMALL;
    }

    private processElectionCandidates(
        config: PDFConfig,
        electionInformation: ElectionInformation,
        ballotBoxResults: BallotBoxResults,
    ): void {
        const candidateIdentificationList: string[] = electionInformation.candidates.map(
            candidate => candidate.candidateIdentification,
        );
        this.addCandidatesTable(
            config,
            electionInformation,
            candidateIdentificationList,
            ballotBoxResults,
        );
        this.addWriteInsTable(config, electionInformation, ballotBoxResults);
    }

    private addCandidatesTable(
        config: PDFConfig,
        electionInformation: ElectionInformation,
        candidateIdentificationList: string[],
        ballotBoxResults: BallotBoxResults,
    ): void {
        const data = [];
        candidateIdentificationList.forEach(candidateIdentification => {
            const name = this.translatableTextPipe.transform(
                getCandidateText(electionInformation, candidateIdentification),
            );
            const result =
                getCandidateResult(
                    electionInformation.election.electionIdentification,
                    candidateIdentification,
                    ballotBoxResults.electionsResults,
                ) ?? 0;
            data.push([name, `${result}`]);
        });

        if (electionInformation.writeInPositions.length > 0) {
            let writeInsResult = 0;
            electionInformation.writeInPositions.forEach(writeInPosition => {
                const writeInIdentification =
                    electionInformation.election.electionIdentification +
                    '|' +
                    writeInPosition.writeInPositionIdentification;
                if (ballotBoxResults?.writeInsResults?.[writeInIdentification]) {
                    writeInsResult +=
                        ballotBoxResults.writeInsResults[writeInIdentification].length;
                }
            });
            data.push([
                this.translateService.instant('result.document.label.writeInPositions'),
                `${writeInsResult}`,
            ]);
        }

        PDFUtils.checkPageBreak(config, 30);

        const tableOptions = {
            columnStyles: {
                0: { cellWidth: 'auto' },
                1: { cellWidth: 50 },
            },
        };

        PDFUtils.createTable(
            config,
            [
                this.translateService.instant('result.document.label.candidateName'),
                this.translateService.instant('result.document.label.candidateVotes'),
            ],
            data,
            tableOptions,
        );
    }

    private addWriteInsTable(
        config: PDFConfig,
        electionInformation: ElectionInformation,
        ballotBoxResults: BallotBoxResults,
    ): void {
        const data = [];

        const writeInsValues: string[] = [];
        electionInformation.writeInPositions.forEach(writeInPosition => {
            const writeInIdentification =
                electionInformation.election.electionIdentification +
                '|' +
                writeInPosition.writeInPositionIdentification;
            if (ballotBoxResults?.writeInsResults?.[writeInIdentification]) {
                writeInsValues.push(...ballotBoxResults.writeInsResults[writeInIdentification]);
            }
        });

        if (writeInsValues.length > 0) {
            writeInsValues.sort((a, b) => a.localeCompare(b));
            writeInsValues.forEach((writeIn, i) => data.push([i + 1, `${writeIn}`]));

            PDFUtils.checkPageBreak(config, 30);
            config.y += LINE_HEIGHTS.SECTION;
            PDFUtils.createTable(
                config,
                ['#', this.translateService.instant('result.document.label.writeInPositions')],
                data,
            );
        }
    }

    private addSignatureSection(config: PDFConfig, translationKeyPrefix: string) {
        config.doc.addPage('a4', 'portrait'); // Reset to portrait for final section
        config.y = MARGINS.TOP; // Reset y position for new page
        const pageWidth = config.doc.internal.pageSize.getWidth();

        PDFUtils.createSectionHeader(
            config,
            this.translateService.instant(`${translationKeyPrefix}.title`),
        );

        // Add confirmation text
        config.y += 6;
        config.doc.setFontSize(FONT_SIZES.NORMAL);
        config.doc.text(
            this.translateService.instant(`${translationKeyPrefix}.signersConfirmation`),
            config.x,
            config.y,
        );

        config.x += 10; // Adjust x position for signature section
        const nameLabel =
            this.translateService.instant(`${translationKeyPrefix}.name`) +
            '  __________________________';
        const signatureLabel =
            this.translateService.instant(`${translationKeyPrefix}.signature`) +
            '  __________________________';

        const numberOfSignatures = 6;
        for (let i = 0; i < numberOfSignatures; i++) {
            config.y += 25;
            config.doc.text(nameLabel, config.x, config.y);
            config.doc.text(signatureLabel, pageWidth / 2, config.y);
        }
    }

    private finalizeDocument(config: PDFConfig, filename: string, callback: Function): void {
        this.addFooter(config.doc, filename);
        config.doc.save(filename);
        callback();
    }

    private addFooter(doc: jsPDF, filename: string): void {
        const pageCount = doc.getNumberOfPages();
        for (let i = 1; i <= pageCount; i++) {
            doc.setPage(i);
            doc.setFontSize(FONT_SIZES.TINY);
            doc.setTextColor(COLORS.MUTED_TEXT);
            doc.text(
                filename,
                MARGINS.LEFT,
                doc.internal.pageSize.getHeight() - MARGINS.FOOTER.BOTTOM,
            );
            const pageCountText = `${String(i)}/${pageCount}`;
            const pageCountTextWidth = doc.getTextWidth(pageCountText);
            doc.text(
                pageCountText,
                doc.internal.pageSize.getWidth() - MARGINS.RIGHT - pageCountTextWidth,
                doc.internal.pageSize.getHeight() - MARGINS.FOOTER.BOTTOM,
            );
        }
    }
}
