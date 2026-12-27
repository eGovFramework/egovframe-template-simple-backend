/*
 * Copyright 2008-2009 MOPAS(Ministry of Public Administration and Security).
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package egovframework.com.cmm.filter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

public class HTMLTagFilterRequestWrapper extends HttpServletRequestWrapper {

	public HTMLTagFilterRequestWrapper(HttpServletRequest request) {
		super(request);
	}

	@Override
	public String[] getParameterValues(String parameter) {
		String[] values = super.getParameterValues(parameter);
		if (values == null) {
			return null;
		}

		String[] escapedValues = new String[values.length];
		for (int i = 0; i < values.length; i++) {
			escapedValues[i] = escapeHtml(values[i]);
		}
		return escapedValues;
	}

	@Override
	public String getParameter(String parameter) {
		return escapeHtml(super.getParameter(parameter));
	}

	private static String escapeHtml(String value) {
		if (value == null) {
			return null;
		}

		StringBuffer escaped = null;
		int start = 0;
		for (int i = 0; i < value.length(); i++) {
			String entity = switch (value.charAt(i)) {
				case '<' -> "&lt;";
				case '>' -> "&gt;";
				case '&' -> "&amp;";
				case '"' -> "&quot;";
				case '\'' -> "&apos;";
				default -> null;
			};
			if (entity == null) {
				continue;
			}
			if (escaped == null) {
				escaped = new StringBuffer(value.length());
			}
			escaped.append(value, start, i).append(entity);
			start = i + 1;
		}
		return escaped == null ? value : escaped.append(value, start, value.length()).toString();
	}

}
