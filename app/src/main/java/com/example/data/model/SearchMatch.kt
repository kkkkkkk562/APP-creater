package com.example.data.model

data class SearchMatch(
    val filePath: String,
    val fileName: String,
    val lineNumber: Int,
    val lineContent: String,
    val matchStartIndex: Int,
    val matchEndIndex: Int
)

data class FileSearchResult(
    val file: ProjectFile,
    val matches: List<SearchMatch>
)
