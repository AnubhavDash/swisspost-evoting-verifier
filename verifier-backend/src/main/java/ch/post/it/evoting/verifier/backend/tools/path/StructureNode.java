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

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import java.nio.file.Path;

public record StructureNode(PathType type, Path parentPath, String qualifier, int count, boolean dynamicAncestor) {

	public StructureNode {
		checkNotNull(type);
		checkNotNull(parentPath);
		checkNotNull(qualifier);
		checkArgument(!qualifier.isBlank(), "The structure node qualifier must not be blank. [structureNode: %s]", qualifier);

		if (PathType.FILE.equals(type)) {
			checkArgument(count > 0, "The count must be greater than 0 for structure nodes of type FILE. [structureNode: %s]", qualifier);
		}
	}
}
