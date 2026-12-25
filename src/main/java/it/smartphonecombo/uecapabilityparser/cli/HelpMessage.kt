package it.smartphonecombo.uecapabilityparser.cli

import it.smartphonecombo.uecapabilityparser.model.LogType

object HelpMessage {
    const val INPUT =
        "A list of capability sources separated by comma. " +
            "These inputs combined must represent a single capability source, if you want to parse different capabilities you can provide multiple --input"
    val TYPE: String
        get() =
            LogType.validEntries.joinToString(
                prefix = "Type of capability. Valid values are: ",
                transform = { "${it.name} (${it.description})" },
            )

    const val SUBTYPES =
        """A list of subtypes separated by comma, one for each capability source, applicable only to --type H.
            Valid values are: LTE (rat-type EUTRA or LTE UE capability information),
             NR (rat-type NR or NR UE capability information),
             ENDC (rat-type EUTRA-NR)"""
    const val CSV =
        """Output a csv, if "-" is the csv will be output to standard output.
        Some parsers output multiple CSVs, in these cases "-LTECA", "-NRCA", "-ENDC",
        "-NRDC" will be added before the extension"""
    const val UE_LOG =
        """Output the uelog, if "-" is specified the uelog will be output to standard output"""
    const val DEBUG = "Print debug info"
    const val JSON_PRETTY_PRINT = "Specifies whether resulting JSONs should be pretty-printed"
    const val JSON =
        """Output a JSON file representing the serialization of capabilities data.
         If "-" is provided in place of a file name, this will json be outputted to standard output.
         For multiple --input an array is returned."""
    const val PORT = """Listen to the port passed as value, for value 0 a random port is used"""
    const val STORE = "Store the capabilities in the given directory for further retrieval"
    const val COMPRESSION =
        "Compress new stored capabilities, it doesn't affect the ability to read already compressed capabilities"
    const val REPARSE =
        """Re-parse stored capabilities with the given strategy. 
            Valid values are "off" (feature disabled), 
            "force" (always re-parse),
            "auto" (re-parse when parser version and resulting capabilities differs).
            A backup of the re-parsed data is kept in the backup folder.
            Note: --compression affects the capabilities re-parsed."""
    const val ERROR_PARSING_FAILED =
        "Parsing failed. The input is invalid, empty, not supported or contains no capabilities.\n" +
            "Check the log type and the file.\n" +
            "If you think this is wrong, or you want support for this format, open an issue: " +
            "https://github.com/handymenny/uecapabilityparser/issues/new"
    const val ERROR_TYPE_INPUT_MISMATCH = "A --type must be provided for each --input."
    const val ERROR_SUBTYPES_TYPE_MISMATCH =
        "A --sub-types must be provided for each --type H, it shouldn't be provided for other types."
    const val ERROR_SUBTYPES_INPUT_MISMATCH =
        "Each --sub-types must provide the same quantity of items as the corresponding --input."
    const val ERROR_SUBTYPES_DUPLICATE =
        "A subtype cannot appear multiple times in the same --sub-types."
    const val ERROR_MULTIPLE_INPUTS_UNSUPPORTED =
        "Type P, E, SHNR, SHLTE, DLF, QMDL, HDF, SDM, NSG don't support multiple inputs in one --input option. Use multiple --input instead."
    const val MAX_REQUEST_SIZE = "Max request size (in Bytes) that this server should accept."
    const val MAX_THREADS =
        "Max number of threads to use for parallelized operations. The number of threads will never exceed 64 or the number of cores (whichever is lower)."
    const val SCAT_TIMEOUT =
        "Max time (in Seconds) to wait for scat to process a log, after that scat is killed."
    const val CUSTOM_CSS = "Inject custom css in Web UI"
    const val CUSTOM_JS = "Inject custom js in Web UI"
    const val CORS_ORIGIN =
        "Website allowed to call the API, e.g. https://example.org. Can be repeated. If not set, any website is allowed. To use the Web UI, its own address must be listed too"
    const val CORS_WARNING =
        "Warning: to use the Web UI, also pass to --cors-origin the address you open it with. Behind a reverse proxy it's the public one, e.g. https://parser.example.org, otherwise e.g. http://localhost:8080 (use a fixed --port)"
    const val LIBRARY_CACHE =
        "Number of items to cache, each items occupies ~4-80KB of RAM. 0 = disabled, -1 = unlimited."
    const val ANNOYING_MESSAGE_OPTION = "Don't ask to support the project"
    val ANNOYING_MESSAGE =
        """
        ----------------------------------------------------
        | Found UE Capability Parser useful?               |
        | Support its development!                         |
        | More info on GitHub:                             |
        | https://github.com/handymenny/uecapabilityparser |
        ----------------------------------------------------

        """
            .trimIndent()
}
