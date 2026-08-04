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
package ch.post.it.evoting.verifier.backend.tools.path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("PathService calling")
class PathServiceTest {

	private static PathService pathService;

	@BeforeAll
	static void setUpAll() {
		pathService = new PathService();
	}

	@Nested
	@DisplayName("matchesStructureKey")
	class MatchesStructureKeyTests {

		@Nested
		@DisplayName("for TALLY_COMPONENT_ECH0222 with")
		class TallyComponentECH0222 {

			@ParameterizedTest
			@DisplayName("valid eCH-0222 filename matches")
			@ValueSource(strings = {
					"tally/eCH-0222_v3-1_NE_20231124_TT05.xml",
					"tally/eCH-0222_v1-0_someAlias.xml",
					"tally/eCH-0222_v10-25_election-2026.xml",
					"tally/eCH-0222_v3-1_alias_with_underscores.xml",
					"tally/eCH-0222_v2-0_my_event.xml"
			})
			void validEch0222FileNameMatches(final String fileName) {
				assertTrue(pathService.matchesStructureKey(StructureKey.TALLY_COMPONENT_ECH0222, fileName));
			}

			@ParameterizedTest
			@DisplayName("invalid eCH-0222 filename not matching naming convention does not match")
			@ValueSource(strings = {
					"tally/eCH-0222_event123.xml",
					"tally/eCH-0222_some-valid-name.xml",
					"tally/eCH-0222_20261231.xml",
					"tally/eCH-0222_v3_alias.xml",
					"tally/eCH-0222_v-1_alias.xml",
					"tally/eCH-0222_va-1_alias.xml",
					"tally/eCH-0222_v3-1.xml"
			})
			void invalidEch0222FileNameDoesNotMatch(final String fileName) {
				assertFalse(pathService.matchesStructureKey(StructureKey.TALLY_COMPONENT_ECH0222, fileName));
			}

			@ParameterizedTest
			@DisplayName("invalid eCH-0222 filename containing path traversal does not match")
			@ValueSource(strings = {
					"tally/eCH-0222_v3-1_/../../../zip-slip-outside.xml",
					"tally/eCH-0222_v3-1_/etc/passwd.xml",
					"tally/eCH-0222_v3-1_subdir/file.xml",
					"tally/eCH-0222_v3-1_foo\\bar.xml"
			})
			void pathTraversalEch0222FileNameDoesNotMatch(final String fileName) {
				assertFalse(pathService.matchesStructureKey(StructureKey.TALLY_COMPONENT_ECH0222, fileName));
			}
		}
	}
}
