package com.toolbox.utilities.tools.framework

import com.toolbox.utilities.tools.extra.ExtraTools
import com.toolbox.utilities.tools.archive.ArchiveTools
import com.toolbox.utilities.tools.business.BusinessTools
import com.toolbox.utilities.tools.calc.CalcTools
import com.toolbox.utilities.tools.career.CareerTools
import com.toolbox.utilities.tools.color.ColorTools
import com.toolbox.utilities.tools.creator.CreatorTools
import com.toolbox.utilities.tools.design.DesignWritingTools
import com.toolbox.utilities.tools.dev.DevTools
import com.toolbox.utilities.tools.docx.DocxTools
import com.toolbox.utilities.tools.image.ImageTools
import com.toolbox.utilities.tools.lifestyle.LifestyleTools
import com.toolbox.utilities.tools.media.MediaTools
import com.toolbox.utilities.tools.mlkit.MlKitTools
import com.toolbox.utilities.tools.pdf.PdfTools
import com.toolbox.utilities.tools.productivity.ProductivityTools
import com.toolbox.utilities.tools.qr.QrTools
import com.toolbox.utilities.tools.security.SecurityTools
import com.toolbox.utilities.tools.text.TextTools

/** Central lookup of spec-driven tools by id. */
object ToolSpecs {
    private val all: Map<String, ToolSpec> by lazy {
        (PdfTools.specs + ExtraTools.specs + ImageTools.specs + TextTools.specs + CalcTools.specs + DevTools.specs +
            SecurityTools.specs + ArchiveTools.specs + DocxTools.specs + MediaTools.specs +
            ColorTools.specs + QrTools.specs + MlKitTools.specs + BusinessTools.specs +
            ProductivityTools.specs + CareerTools.specs + CreatorTools.specs +
            DesignWritingTools.specs + LifestyleTools.specs).associateBy { it.id }
    }

    fun get(id: String): ToolSpec? = all[id]
}
