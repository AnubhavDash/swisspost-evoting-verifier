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
package ch.post.it.evoting.verifier.backend.processor;

import static ch.post.it.evoting.evotinglibraries.protocol.algorithms.channelsecurity.StreamableSymmetricEncryptionDecryptionService.validateCiphertextSize;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import ch.post.it.evoting.evotinglibraries.domain.validations.FailedValidationException;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.channelsecurity.StreamableSymmetricEncryptionDecryptionService;
import ch.post.it.evoting.verifier.backend.caching.GqGroupCacheWarmUpProperties;
import ch.post.it.evoting.verifier.backend.dto.DatasetConfigurationContext;
import ch.post.it.evoting.verifier.backend.tools.DatasetExtractionException;
import ch.post.it.evoting.verifier.backend.tools.DatasetService;
import ch.post.it.evoting.verifier.backend.tools.DatasetType;
import ch.post.it.evoting.verifier.backend.tools.DirectoryService;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.tools.path.PathService;

@DisplayName("VerifierProcessor setDataset with")
class VerifierProcessorTest {

	private static final char[] PASSWORD = "Password_Password_123456".toCharArray();

	@TempDir
	private Path tempDir;

	private DatasetService datasetService;
	private DirectoryService directoryService;
	private StreamableSymmetricEncryptionDecryptionService encryptionDecryptionService;
	private VerifierProcessor verifierProcessor;
	private Path dataset;

	@BeforeEach
	void setUp() {
		datasetService = mock(DatasetService.class);
		directoryService = mock(DirectoryService.class);
		encryptionDecryptionService = mock(StreamableSymmetricEncryptionDecryptionService.class);
		verifierProcessor = new VerifierProcessor(mock(ApplicationContext.class), mock(PathService.class), mock(ApplicationEventPublisher.class),
				datasetService, mock(ElectionDataExtractionService.class), directoryService, encryptionDecryptionService, PASSWORD,
				mock(GqGroupCacheWarmUpProperties.class));

		dataset = tempDir.resolve("dataset.zip");
	}

	@Test
	@DisplayName("a context dataset with a null filename or file path is rejected")
	void nullContextDatasetArguments() {
		assertThrows(NullPointerException.class, () -> verifierProcessor.setDataset(null, DatasetType.CONTEXT, dataset));
		assertThrows(NullPointerException.class, () -> verifierProcessor.setDataset("dataset.zip", DatasetType.CONTEXT, null));
	}

	@Test
	@DisplayName("a tally dataset with a null filename or file path is rejected")
	void nullTallyDatasetArguments() {
		assertThrows(NullPointerException.class, () -> verifierProcessor.setDataset(null, DatasetType.TALLY, dataset));
		assertThrows(NullPointerException.class, () -> verifierProcessor.setDataset("dataset.zip", DatasetType.TALLY, null));
	}

	@Test
	@DisplayName("a tally dataset is rejected when no context dataset has been uploaded")
	void tallyDatasetWithoutContext() {
		final NullPointerException exception = assertThrows(NullPointerException.class,
				() -> verifierProcessor.setDataset("dataset.zip", DatasetType.TALLY, dataset));

		assertTrue(exception.getMessage().contains("A context dataset must be uploaded first."));
	}

	@Test
	@DisplayName("an oversized context dataset throws FailedValidationException before modifying the state")
	void oversizedContextDataset() {
		final DatasetConfigurationContext currentContext = mock(DatasetConfigurationContext.class);
		ReflectionTestUtils.setField(verifierProcessor, "datasetConfigurationContext", currentContext);

		final FailedValidationException exception = assertThrows(FailedValidationException.class,
				() -> setDatasetWithFailingSizeValidation(DatasetType.CONTEXT));

		assertTrue(exception.getMessage().contains("size validation failed"));
		assertSame(currentContext, ReflectionTestUtils.getField(verifierProcessor, "datasetConfigurationContext"));
		verifyNoInteractions(datasetService, directoryService, encryptionDecryptionService);
	}

	@Test
	@DisplayName("an oversized tally dataset throws FailedValidationException before modifying the state")
	void oversizedTallyDataset() {
		ReflectionTestUtils.setField(verifierProcessor, "datasetConfigurationContext", mock(DatasetConfigurationContext.class));

		final FailedValidationException exception = assertThrows(FailedValidationException.class,
				() -> setDatasetWithFailingSizeValidation(DatasetType.TALLY));

		assertTrue(exception.getMessage().contains("size validation failed"));
		verifyNoInteractions(datasetService, directoryService, encryptionDecryptionService);
	}

	private void setDatasetWithFailingSizeValidation(final DatasetType datasetType) throws DatasetExtractionException {
		try (final MockedStatic<StreamableSymmetricEncryptionDecryptionService> mockedService = mockStatic(
				StreamableSymmetricEncryptionDecryptionService.class)) {
			mockedService.when(() -> validateCiphertextSize(dataset)).thenThrow(new FailedValidationException("size validation failed"));
			try {
				verifierProcessor.setDataset("dataset.zip", datasetType, dataset);
			} finally {
				mockedService.verify(() -> validateCiphertextSize(dataset));
			}
		}
	}
}
