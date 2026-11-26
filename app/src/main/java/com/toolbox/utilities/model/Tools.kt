package com.toolbox.utilities.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

enum class Category(val id: String, val title: String, val subtitle: String, val icon: ImageVector, val tint: Long) {
    PDF("pdf", "PDF Tools", "Merge, split, sign, annotate", Icons.Rounded.PictureAsPdf, 0xFFE5484D),
    CONVERTER("convert", "File Converter", "Images, data, video, audio", Icons.Rounded.SwapHoriz, 0xFF2F80ED),
    DOCX("docx", "DOCX Tools", "Word documents", Icons.Rounded.Description, 0xFF2B6CB0),
    AUDIO("audio", "Audio Tools", "Trim, merge, clean up", Icons.Rounded.GraphicEq, 0xFFF2994A),
    PHOTO("photo", "Photo Tools", "Compress, resize, clean", Icons.Rounded.PhotoLibrary, 0xFF27AE60),
    VIDEO("video", "Video Tools", "Trim, compress, convert", Icons.Rounded.Videocam, 0xFF9B51E0),
    QR("qr", "QR & Barcode", "Scan and generate", Icons.Rounded.QrCode2, 0xFF17201B),
    SCANNER("scanner", "Scanner", "Documents to PDF", Icons.Rounded.DocumentScanner, 0xFF0E8B4A),
    TEXT("text", "Text Utilities", "Count, convert, compare", Icons.Rounded.TextFields, 0xFF00A3A3),
    CALC("calc", "Unit & Calculator", "Converters and calculators", Icons.Rounded.Calculate, 0xFFF5B400),
    ARCHIVE("archive", "Archive Tools", "Zip, unzip, extract", Icons.Rounded.FolderZip, 0xFF8D6E63),
    COLOR("color", "Color Tools", "Pick, extract, convert", Icons.Rounded.Palette, 0xFFEB5757),
    CARD("card", "Business Card / OCR", "Scan cards to contacts", Icons.Rounded.ContactPage, 0xFF6C5CE7),
    SECURITY("security", "Password & Security", "Generate and protect", Icons.Rounded.Lock, 0xFF2D3436),
    DEV("dev", "Developer Utilities", "JSON, hashes, UUIDs", Icons.Rounded.Code, 0xFF0984E3),
    SMART("smart", "Smart AI (ML Kit)", "On-device vision & language", Icons.Rounded.AutoAwesome, 0xFF00B894),
    BUSINESS("business", "Business & Freelancer", "Invoicing, calculators, money tools", Icons.Rounded.Storefront, 0xFF1A73E8),
    PRODUCTIVITY("productivity", "Productivity", "Timers, trackers, journals", Icons.Rounded.Bolt, 0xFF00897B),
    CAREER("career", "Career", "Resumes, job tracking, salary", Icons.Rounded.Work, 0xFF6D4AFF),
    CREATOR("creator", "Creator & Marketing", "Content tools for creators", Icons.Rounded.Campaign, 0xFFFF6B6B),
    DESIGN("design", "Design & Writing", "Colors, generators, typography", Icons.Rounded.Brush, 0xFFFF9F1C),
    LIFESTYLE("lifestyle", "Lifestyle & Fun", "Life calculators and quick fun", Icons.Rounded.Celebration, 0xFF2ECC71),
}

data class Tool(
    val id: String,
    val name: String,
    val description: String,
    val category: Category,
    val isPro: Boolean,
    val icon: ImageVector,
    /** true when the tool has a bespoke screen instead of the generic spec-driven one */
    val custom: Boolean = false,
    val keywords: String = "",
)

object ToolRegistry {

    private fun t(id: String, name: String, desc: String, cat: Category, pro: Boolean, icon: ImageVector, custom: Boolean = false, kw: String = "") =
        Tool(id, name, desc, cat, pro, icon, custom, kw)

    val tools: List<Tool> = listOf(
        // ---- PDF ----
        t("pdf_to_images", "PDF → Images", "Render pages to JPG/PNG", Category.PDF, false, Icons.Rounded.Image, kw = "render export"),
        t("pdf_merge", "Merge PDFs", "Combine several PDFs into one", Category.PDF, true, Icons.Rounded.CallMerge, kw = "combine join"),
        t("pdf_split", "Split PDF", "Split by page ranges", Category.PDF, true, Icons.Rounded.CallSplit),
        t("pdf_reorder", "Reorder pages", "Change the page order", Category.PDF, true, Icons.Rounded.Reorder),
        t("pdf_delete", "Delete pages", "Remove selected pages", Category.PDF, true, Icons.Rounded.DeleteSweep),
        t("pdf_rotate", "Rotate pages", "Rotate all or selected pages", Category.PDF, true, Icons.Rounded.Rotate90DegreesCw),
        t("pdf_crop", "Crop pages", "Trim page margins", Category.PDF, true, Icons.Rounded.Crop),
        t("pdf_compress", "Compress PDF", "Shrink embedded images", Category.PDF, true, Icons.Rounded.Compress),
        t("pdf_compress_target", "Compress PDF to a size", "Hit a target like 200 KB for upload portals", Category.PDF, true, Icons.Rounded.Compress, kw = "shrink reduce kb mb under limit upload portal application"),
        t("pdf_protect", "Password protect", "Encrypt a PDF with a password", Category.PDF, true, Icons.Rounded.Lock),
        t("pdf_unlock", "Remove password", "Decrypt a protected PDF", Category.PDF, true, Icons.Rounded.LockOpen),
        t("pdf_sign", "Sign PDF", "Draw your signature and stamp it", Category.PDF, true, Icons.Rounded.Draw, custom = true, kw = "signature"),
        t("pdf_annotate", "Annotate PDF", "Highlight, underline, notes, freehand", Category.PDF, true, Icons.Rounded.EditNote, custom = true, kw = "markup"),
        t("pdf_watermark", "Watermark", "Add a text watermark", Category.PDF, true, Icons.Rounded.BrandingWatermark),
        t("pdf_page_numbers", "Add page numbers", "Stamp page numbers", Category.PDF, true, Icons.Rounded.FormatListNumbered),
        t("pdf_fill_form", "Fill form fields", "Fill AcroForm fields", Category.PDF, true, Icons.Rounded.Checklist),
        t("images_to_pdf", "Images → PDF", "Combine photos into a PDF", Category.PDF, true, Icons.Rounded.PictureAsPdf),
        t("pdf_ocr", "Extract text (OCR)", "Recognize text on every page", Category.PDF, true, Icons.Rounded.TextSnippet, kw = "ocr recognize"),

        // ---- File converter ----
        t("image_convert_batch", "Batch image convert", "HEIC/PNG/WebP/BMP/JPG, many files", Category.CONVERTER, true, Icons.Rounded.Collections, kw = "tiff webp bmp png"),
        t("csv_json", "CSV ↔ JSON", "Convert tabular data both ways", Category.CONVERTER, true, Icons.Rounded.DataObject),
        t("video_to_gif", "Video → GIF", "Make an animated GIF", Category.CONVERTER, true, Icons.Rounded.Gif),

        // ---- DOCX ----
        t("docx_to_text", "DOCX → plain text", "Extract the text of a Word file", Category.DOCX, false, Icons.Rounded.Notes),
        t("docx_to_pdf", "DOCX → PDF", "Convert Word text to PDF", Category.DOCX, true, Icons.Rounded.PictureAsPdf),
        t("docx_merge", "Merge DOCX", "Combine several documents", Category.DOCX, true, Icons.Rounded.CallMerge),
        t("docx_replace", "Find & replace", "Replace words in a DOCX", Category.DOCX, true, Icons.Rounded.FindReplace),
        t("docx_strip", "Strip formatting", "Normalize fonts and styles", Category.DOCX, true, Icons.Rounded.FormatClear),

        // ---- Audio ----
        t("audio_trim", "Trim / cut", "Keep a section of an audio file", Category.AUDIO, false, Icons.Rounded.ContentCut),
        t("audio_merge", "Merge clips", "Join audio files back to back", Category.AUDIO, true, Icons.Rounded.CallMerge),
        t("audio_format", "Format convert", "Convert to M4A/AAC/WAV", Category.AUDIO, true, Icons.Rounded.SwapHoriz, kw = "mp3 m4a wav aac"),
        t("audio_volume", "Normalize / boost", "Level or boost the volume", Category.AUDIO, true, Icons.Rounded.VolumeUp),
        t("audio_silence", "Silence auto-trim", "Remove silence at both ends", Category.AUDIO, true, Icons.Rounded.VolumeOff),
        t("audio_speed", "Speed / pitch", "Change tempo and pitch", Category.AUDIO, true, Icons.Rounded.Speed),
        t("audio_extract", "Extract audio from video", "Save the soundtrack of a video", Category.AUDIO, true, Icons.Rounded.MusicNote, kw = "soundtrack mp4 video to audio"),
        t("audio_denoise", "Noise reduction", "Basic noise gate", Category.AUDIO, true, Icons.Rounded.Hearing),

        // ---- Photo ----
        t("photo_crop_rotate", "Crop / rotate", "Rotate, flip and crop", Category.PHOTO, false, Icons.Rounded.Crop),
        t("photo_convert", "Format convert", "JPG, PNG, WebP, BMP", Category.PHOTO, false, Icons.Rounded.SwapHoriz, kw = "heic heif tiff webp png jpg"),
        t("photo_compress", "Compress", "Reduce file size", Category.PHOTO, true, Icons.Rounded.Compress),
        t("photo_resize", "Batch resize", "Resize many photos at once", Category.PHOTO, true, Icons.Rounded.PhotoSizeSelectLarge),
        t("photo_watermark", "Watermark", "Text watermark on photos", Category.PHOTO, true, Icons.Rounded.BrandingWatermark),
        t("photo_exif", "EXIF / metadata strip", "Remove location and camera info", Category.PHOTO, true, Icons.Rounded.PrivacyTip, kw = "privacy gps"),
        t("photo_duplicates", "Duplicate finder", "Find near-identical photos", Category.PHOTO, true, Icons.Rounded.ContentCopy),
        t("photo_bg_remove", "Background removal", "On-device person cut-out", Category.PHOTO, true, Icons.Rounded.PersonRemove, kw = "segmentation"),
        t("id_photo", "ID / passport photo", "Face-centred crop, clean background, print sheet", Category.PHOTO, true, Icons.Rounded.AccountBox, kw = "passport visa id picture portrait headshot"),

        // ---- Video ----
        t("video_trim", "Trim / cut", "Cut a clip from a video", Category.VIDEO, false, Icons.Rounded.ContentCut),
        t("video_merge", "Merge videos", "Join clips together", Category.VIDEO, true, Icons.Rounded.CallMerge),
        t("video_compress", "Compress", "Smaller file, same content", Category.VIDEO, true, Icons.Rounded.Compress),
        t("video_mute", "Mute video", "Remove the audio track", Category.VIDEO, true, Icons.Rounded.VolumeOff),
        t("video_convert", "Format convert", "Re-encode to MP4 (H.264/H.265)", Category.VIDEO, true, Icons.Rounded.SwapHoriz),
        t("video_speed", "Speed change", "Slow motion or fast forward", Category.VIDEO, true, Icons.Rounded.Speed),
        t("video_rotate_crop", "Rotate / crop", "Rotate or crop the frame", Category.VIDEO, true, Icons.Rounded.Rotate90DegreesCw),
        t("video_frames", "Frame extract", "Grab still frames", Category.VIDEO, true, Icons.Rounded.BurstMode),

        // ---- QR ----
        t("qr_scan", "Scan", "Scan QR codes & barcodes", Category.QR, false, Icons.Rounded.QrCodeScanner, custom = true),
        t("qr_generate", "Generate QR", "Text, URL, Wi-Fi, contact", Category.QR, false, Icons.Rounded.QrCode2, custom = true),
        t("qr_batch", "Batch generate", "One QR per line", Category.QR, true, Icons.Rounded.GridView),
        t("qr_history", "Scan history", "Local history & export", Category.QR, false, Icons.Rounded.History, custom = true),

        // ---- Scanner ----
        t("scan_single", "Document scan → image", "Edge detection & perspective fix", Category.SCANNER, false, Icons.Rounded.DocumentScanner, custom = true),
        t("scan_multi_pdf", "Multi-page scan → PDF", "Scan many pages into a PDF", Category.SCANNER, true, Icons.Rounded.PictureAsPdf, custom = true),
        t("scan_ocr", "OCR text extract", "Recognize text from a photo", Category.SCANNER, true, Icons.Rounded.TextSnippet),

        // ---- Text ----
        t("text_count", "Word / character count", "Words, characters, lines", Category.TEXT, false, Icons.Rounded.Numbers),
        t("text_case", "Case converter", "UPPER, lower, Title, camel…", Category.TEXT, false, Icons.Rounded.TextFormat),
        t("text_diff", "Text diff / compare", "Line by line differences", Category.TEXT, false, Icons.Rounded.Difference),
        t("text_replace", "Find & replace", "Plain or regex replace", Category.TEXT, false, Icons.Rounded.FindReplace),
        t("text_regex", "Regex tester", "Test patterns against text", Category.TEXT, false, Icons.Rounded.Pattern),

        // ---- Calculators & units ----
        t("calc_units", "Unit converter", "Length, weight, volume, temp", Category.CALC, false, Icons.Rounded.Straighten),
        t("calc_cooking", "Cooking converter", "Cups, tbsp, ml, grams", Category.CALC, false, Icons.Rounded.Restaurant),
        t("calc_currency", "Currency converter", "Live rates, works offline too", Category.CALC, false, Icons.Rounded.CurrencyExchange, kw = "cedi ghs forex exchange naira dollar rates"),
        t("calc_loan", "Loan / EMI", "Monthly payment & interest", Category.CALC, false, Icons.Rounded.AccountBalance),
        t("calc_bmi", "BMI calculator", "Body mass index", Category.CALC, false, Icons.Rounded.MonitorWeight),
        t("calc_date", "Date / age", "Days between dates, age", Category.CALC, false, Icons.Rounded.Event),
        t("calc_percent", "Percentage", "Percent of, change, ratio", Category.CALC, false, Icons.Rounded.Percent),
        t("calculator", "Calculator", "Everyday calculator", Category.CALC, false, Icons.Rounded.Calculate, custom = true),

        // ---- Archive ----
        t("zip_extract", "Unzip", "Extract a ZIP archive", Category.ARCHIVE, false, Icons.Rounded.Unarchive),
        t("zip_create", "Zip / compress", "Zip a set of files", Category.ARCHIVE, true, Icons.Rounded.Archive),
        t("archive_extract", "Extract RAR / 7z", "Read-only extraction", Category.ARCHIVE, true, Icons.Rounded.FolderZip),

        // ---- Color ----
        t("color_picker", "Color picker", "Tap a photo to pick a color", Category.COLOR, false, Icons.Rounded.Colorize, custom = true),
        t("color_palette", "Palette extractor", "Dominant colors of an image", Category.COLOR, false, Icons.Rounded.Palette),
        t("color_convert", "HEX / RGB / HSL", "Convert between formats", Category.COLOR, false, Icons.Rounded.SwapHoriz),

        // ---- Business card ----
        t("card_scan", "Scan business card", "Extract name, phone, email", Category.CARD, true, Icons.Rounded.ContactPage, custom = true),

        // ---- Security ----
        t("pw_generate", "Password generator", "Strong random passwords", Category.SECURITY, false, Icons.Rounded.Password),
        t("pw_strength", "Strength checker", "Entropy & crack-time estimate", Category.SECURITY, false, Icons.Rounded.Security),
        t("secure_notes", "Secure notes", "Encrypted on-device notes", Category.SECURITY, true, Icons.Rounded.EnhancedEncryption, custom = true),

        // ---- Developer ----
        t("dev_base64", "Base64 encode / decode", "Text ↔ Base64", Category.DEV, false, Icons.Rounded.Code, kw = "url encode decode text"),
        t("dev_uuid", "UUID generator", "Random v4 UUIDs", Category.DEV, false, Icons.Rounded.Fingerprint),
        t("dev_json", "JSON formatter", "Pretty print & validate", Category.DEV, false, Icons.Rounded.DataObject),
        t("dev_hash", "Hash generator", "MD5, SHA-1, SHA-256, SHA-512", Category.DEV, false, Icons.Rounded.Tag),

        // ---- Smart / ML Kit ----
        t("ml_labels", "Image labeling", "What is in this photo?", Category.SMART, false, Icons.Rounded.Label),
        t("ml_objects", "Object detection", "Find objects and boxes", Category.SMART, true, Icons.Rounded.CenterFocusStrong),
        t("ml_faces", "Face detection", "Count faces, smiles, eyes", Category.SMART, true, Icons.Rounded.Face),
        t("ml_langid", "Language ID", "Detect the language of text", Category.SMART, false, Icons.Rounded.Language),
        t("ml_translate", "Translate", "Offline translation", Category.SMART, true, Icons.Rounded.Translate),
        t("ml_entities", "Entity extraction", "Dates, phones, addresses…", Category.SMART, true, Icons.Rounded.Insights),
        t("ml_smart_reply", "Smart reply", "Suggest quick replies", Category.SMART, false, Icons.Rounded.Quickreply),

        // ---- Developer (additions) ----
        t("cron_builder", "Cron expression builder", "Build & explain cron schedules", Category.DEV, false, Icons.Rounded.Schedule),
        t("fake_data_generator", "Fake data generator", "Sample names, emails, addresses", Category.DEV, false, Icons.Rounded.Shuffle),
        t("jwt_decoder", "JWT decoder", "Inspect a JSON Web Token", Category.DEV, false, Icons.Rounded.VpnKey),
        t("tech_stack_recommender", "Tech stack recommender", "Suggests a stack for your project", Category.DEV, true, Icons.Rounded.Hub),
        t("url_parser", "URL parser", "Break a URL into its parts", Category.DEV, false, Icons.Rounded.Link),

        // ---- Security (additions) ----
        t("cyber_risk_scorecard", "Cyber risk scorecard", "Score your personal security posture", Category.SECURITY, true, Icons.Rounded.Shield),
        t("cybersecurity_playbook", "Cybersecurity playbook", "Everyday best-practice checklist", Category.SECURITY, false, Icons.Rounded.MenuBook),
        t("ghana_scam_checker", "Ghana scam checker", "Check a suspicious message", Category.SECURITY, false, Icons.Rounded.ReportProblem, kw = "momo fraud 419"),
        t("incident_response", "Incident response guide", "What to do if you've been hacked", Category.SECURITY, false, Icons.Rounded.Emergency),
        t("ip_lookup", "IP address lookup", "Your public IP & rough location", Category.SECURITY, false, Icons.Rounded.Public, kw = "internet"),
        t("phishing_quiz", "Phishing quiz", "Can you spot the scam?", Category.SECURITY, false, Icons.Rounded.Quiz),
        t("privacy_checker", "Privacy checklist", "Self-audit your privacy settings", Category.SECURITY, false, Icons.Rounded.PrivacyTip),
        t("scam_analyzer", "Scam message analyzer", "Heuristic scan of any message", Category.SECURITY, false, Icons.Rounded.GppMaybe),
        t("speed_test", "Internet speed test", "Download speed & latency", Category.SECURITY, false, Icons.Rounded.Speed, kw = "internet"),
        t("whatsapp_audit", "WhatsApp security audit", "Checklist for a safer account", Category.SECURITY, false, Icons.Rounded.Forum),

        // ---- Business & Freelancer ----
        t("adsense_calculator", "AdSense revenue estimator", "Pageviews, CTR & CPC → earnings", Category.BUSINESS, false, Icons.Rounded.AttachMoney),
        t("bill_splitter", "Bill splitter", "Split a bill with tip, evenly or by share", Category.BUSINESS, false, Icons.Rounded.Receipt, kw = "tip gratuity restaurant"),
        t("compound_interest", "Compound interest calculator", "Grow savings or investments over time", Category.BUSINESS, false, Icons.Rounded.TrendingUp),
        t("contract_generator", "Contract generator", "Simple service agreement, ready to sign", Category.BUSINESS, true, Icons.Rounded.Gavel),
        t("ecg_bill_estimator", "ECG bill estimator", "Estimate your Ghana electricity bill", Category.BUSINESS, false, Icons.Rounded.Bolt, kw = "electricity purc"),
        t("expense_tracker", "Expense tracker", "Log expenses and see totals by category", Category.BUSINESS, false, Icons.Rounded.PointOfSale, custom = true),
        t("fire_calculator", "FIRE calculator", "Financial independence target & timeline", Category.BUSINESS, true, Icons.Rounded.LocalFireDepartment),
        t("freelance_rate_calculator", "Freelance rate calculator", "Hourly rate from your income goal", Category.BUSINESS, false, Icons.Rounded.Handshake),
        t("ghana_tax_calculator", "Ghana tax calculator", "PAYE, SSNIT & take-home pay", Category.BUSINESS, false, Icons.Rounded.RequestQuote, kw = "gra paye ssnit"),
        t("invoice_generator", "Invoice generator", "Create a professional invoice PDF", Category.BUSINESS, true, Icons.Rounded.Description),
        t("meeting_cost_calculator", "Meeting cost calculator", "What that meeting really costs", Category.BUSINESS, false, Icons.Rounded.Groups),
        t("momo_fee_calculator", "MoMo fee calculator", "MTN & AT Money transfer fees", Category.BUSINESS, false, Icons.Rounded.PhoneAndroid, kw = "mobile money e-levy"),
        t("mortgage_calculator", "Mortgage calculator", "Monthly payment on a home loan", Category.BUSINESS, true, Icons.Rounded.House),
        t("net_worth_tracker", "Net worth tracker", "Assets minus liabilities, over time", Category.BUSINESS, true, Icons.Rounded.AccountBalanceWallet, custom = true),
        t("paycheck_calculator", "Paycheck calculator", "Estimate net pay from gross salary", Category.BUSINESS, false, Icons.Rounded.Payments),
        t("pricing_calculator", "Pricing calculator", "Cost + margin → sale price", Category.BUSINESS, false, Icons.Rounded.Sell),
        t("roi_calculator", "ROI calculator", "Return on investment, annualized", Category.BUSINESS, false, Icons.Rounded.ShowChart),
        t("savings_goal_visualizer", "Savings goal visualizer", "Track progress toward a savings target", Category.BUSINESS, false, Icons.Rounded.Savings),
        t("startup_cost_calculator", "Startup cost calculator", "Estimate what launching will cost", Category.BUSINESS, true, Icons.Rounded.RocketLaunch),
        t("subscription_tracker", "Subscription tracker", "See what your subscriptions really cost", Category.BUSINESS, false, Icons.Rounded.Subscriptions, custom = true),
        t("business_name_generator", "Business name generator", "Combine words into name ideas", Category.BUSINESS, false, Icons.Rounded.Lightbulb),

        // ---- Productivity ----
        t("brain_dump", "Brain dump", "Empty your head, sort it out later", Category.PRODUCTIVITY, false, Icons.Rounded.Psychology),
        t("countdown_timer", "Countdown timer", "Count down to any date & time", Category.PRODUCTIVITY, false, Icons.Rounded.Timer),
        t("daily_journal", "Daily journal", "A quick dated journal entry", Category.PRODUCTIVITY, false, Icons.Rounded.Book, custom = true),
        t("daily_standup", "Daily standup notes", "Yesterday, today, blockers", Category.PRODUCTIVITY, false, Icons.Rounded.RecordVoiceOver),
        t("decision_matrix", "Decision matrix", "Weigh options against criteria", Category.PRODUCTIVITY, true, Icons.Rounded.TableChart),
        t("decision_wheel", "Decision wheel", "Let chance pick from your options", Category.PRODUCTIVITY, false, Icons.Rounded.Casino),
        t("habit_tracker", "Habit tracker", "Daily check-ins with a streak count", Category.PRODUCTIVITY, false, Icons.Rounded.EventRepeat, custom = true),
        t("idea_parking_lot", "Idea parking lot", "Park ideas so they stop distracting you", Category.PRODUCTIVITY, false, Icons.Rounded.Lightbulb, custom = true),
        t("pomodoro_timer", "Pomodoro timer", "Focused work sprints with breaks", Category.PRODUCTIVITY, false, Icons.Rounded.Timelapse),
        t("statistics_visualizer", "Statistics calculator", "Mean, median, mode, std-dev", Category.PRODUCTIVITY, true, Icons.Rounded.BarChart),
        t("time_tracker", "Time tracker", "Start/stop timers per task", Category.PRODUCTIVITY, false, Icons.Rounded.HourglassBottom, custom = true),
        t("typing_test", "Typing speed test", "Words per minute & accuracy", Category.PRODUCTIVITY, false, Icons.Rounded.Keyboard),
        t("world_clock", "World clock", "Compare times across cities", Category.PRODUCTIVITY, false, Icons.Rounded.Public),

        // ---- Career ----
        t("career_matcher", "Career matcher quiz", "Short quiz → suggested career paths", Category.CAREER, false, Icons.Rounded.Explore),
        t("cover_letter_generator", "Cover letter generator", "Fill in the blanks, get a draft", Category.CAREER, true, Icons.Rounded.Mail),
        t("job_tracker", "Job application tracker", "Track applications end to end", Category.CAREER, false, Icons.Rounded.Work, custom = true),
        t("resume_builder", "Resume builder", "Build a clean one-page resume PDF", Category.CAREER, true, Icons.Rounded.Badge),
        t("salary_comparison", "Salary comparison", "Compare two offers, cost-of-living adjusted", Category.CAREER, false, Icons.Rounded.CompareArrows),

        // ---- Creator & Marketing ----
        t("blog_outline_generator", "Blog outline generator", "Topic → a ready structure", Category.CREATOR, false, Icons.Rounded.Article),
        t("brand_pitch", "Brand pitch generator", "One-line pitch from a few facts", Category.CREATOR, true, Icons.Rounded.Campaign),
        t("content_calendar", "Content calendar", "Plan posts across the week", Category.CREATOR, false, Icons.Rounded.CalendarMonth),
        t("email_subject_tester", "Email subject line scorer", "Length, spam-words, urgency", Category.CREATOR, false, Icons.Rounded.MarkEmailRead),
        t("hashtag_analyzer", "Hashtag analyzer", "Score a hashtag set before posting", Category.CREATOR, false, Icons.Rounded.Tag),
        t("hook_generator", "Hook generator", "Opening lines for your next post", Category.CREATOR, false, Icons.Rounded.AutoAwesome),
        t("hook_scorer", "Hook scorer", "Rate how strong your opening line is", Category.CREATOR, true, Icons.Rounded.Grade),
        t("meme_generator", "Meme generator", "Top & bottom caption on any photo", Category.CREATOR, false, Icons.Rounded.EmojiEmotions),
        t("meta_tag_generator", "Meta tag generator", "Title, description & OG tags", Category.CREATOR, false, Icons.Rounded.Code),
        t("product_description_generator", "Product description builder", "Features → sales-ready copy", Category.CREATOR, true, Icons.Rounded.ShoppingBag),
        t("seo_auditor", "SEO auditor", "Quick on-page SEO check of a URL", Category.CREATOR, true, Icons.Rounded.TravelExplore, kw = "website audit"),
        t("social_caption_generator", "Caption generator", "Hooks, hashtags and emoji, assembled", Category.CREATOR, false, Icons.Rounded.ChatBubble),
        t("viral_post_analyzer", "Viral post checklist", "What top posts have in common", Category.CREATOR, false, Icons.Rounded.Whatshot),
        t("youtube_title_optimizer", "YouTube title scorer", "Length, keywords & curiosity gap", Category.CREATOR, false, Icons.Rounded.SmartDisplay),

        // ---- Design & Writing ----
        t("color_palette_from_base", "Palette from a color", "One color → a full tonal palette", Category.DESIGN, false, Icons.Rounded.Palette),
        t("favicon_generator", "Favicon generator", "Crop a photo into every favicon size", Category.DESIGN, false, Icons.Rounded.Image),
        t("gradient_generator", "Gradient generator", "Two-color gradients with CSS code", Category.DESIGN, false, Icons.Rounded.Gradient),
        t("lorem_ipsum", "Lorem ipsum generator", "Placeholder text, any length", Category.DESIGN, false, Icons.Rounded.Notes),
        t("placeholder_image", "Placeholder image", "Solid-color image at any size", Category.DESIGN, false, Icons.Rounded.Crop169),
        t("text_to_speech", "Text to speech", "Have your device read text aloud", Category.DESIGN, false, Icons.Rounded.RecordVoiceOver),
        t("username_generator", "Username generator", "Handle ideas from a name or word", Category.DESIGN, false, Icons.Rounded.AlternateEmail),

        // ---- Lifestyle & Fun ----
        t("carbon_footprint", "Carbon footprint calculator", "Rough yearly CO₂ estimate", Category.LIFESTYLE, false, Icons.Rounded.Co2),
        t("compatibility_calculator", "Compatibility calculator", "Just-for-fun name compatibility", Category.LIFESTYLE, false, Icons.Rounded.Favorite),
        t("life_calculators", "Life & time calculator", "Days lived, weeks left, and more", Category.LIFESTYLE, false, Icons.Rounded.HourglassTop),
        t("life_progress_bar", "Life progress bar", "How far along the year (or life) is", Category.LIFESTYLE, false, Icons.Rounded.LinearScale),
        t("nutrition_analyzer", "Nutrition analyzer", "Estimate calories from macros", Category.LIFESTYLE, false, Icons.Rounded.Restaurant),
        t("screen_time_calculator", "Screen time calculator", "Weekly screen time, self-reported", Category.LIFESTYLE, false, Icons.Rounded.PhonelinkLock),
        t("tech_trivia_generator", "Tech trivia quiz", "Random tech trivia questions", Category.LIFESTYLE, false, Icons.Rounded.Quiz),
        t("this_day_in_history", "This day in history", "What happened on today's date", Category.LIFESTYLE, false, Icons.Rounded.Event, kw = "live"),
        t("upgrade_calculator", "Should I upgrade?", "Cost-per-year of upgrading your phone", Category.LIFESTYLE, false, Icons.Rounded.PhoneIphone),
        t("water_tracker", "Water intake tracker", "Daily hydration log", Category.LIFESTYLE, false, Icons.Rounded.WaterDrop, custom = true),
    )

    /** Free, high-value tools shown in "Popular" on Home (never Pro-locked, so the first impression is never a lock). */
    val popularFreeIds = listOf("qr_generate", "calc_currency", "zip_extract", "calc_units", "pw_generate", "text_count")

    /** The Ghana-specific tools — shown as "Made for Ghana" on Home when the device region is GH. */
    val ghanaToolIds = listOf("momo_fee_calculator", "ghana_tax_calculator", "ecg_bill_estimator", "scam_analyzer", "calc_currency")

    /** One-tap suggestions on the empty Search screen. */
    val searchSuggestions = listOf("merge pdf", "compress", "scan", "qr", "convert", "unzip", "tax", "momo", "passport photo")

    private val byId = tools.associateBy { it.id }
    fun find(id: String): Tool? = byId[id]
    fun byCategory(category: Category): List<Tool> = tools.filter { it.category == category }

    // "what people type" → "what the tool is called"
    private val synonyms = mapOf(
        "combine" to listOf("merge"), "join" to listOf("merge"), "shrink" to listOf("compress"), "reduce" to listOf("compress"),
        "smaller" to listOf("compress"), "resize" to listOf("compress", "resize"), "unzip" to listOf("extract"), "extract" to listOf("unzip"),
        "photo" to listOf("image"), "picture" to listOf("image", "photo"), "pic" to listOf("image", "photo"), "cut" to listOf("trim", "crop"),
        "mobile" to listOf("momo"), "momo" to listOf("mobile money"), "tax" to listOf("paye"), "money" to listOf("currency"),
    )

    private fun editDistanceAtMostOne(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0; var j = 0; var edits = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) { i++; j++; continue }
            if (++edits > 1) return false
            when { a.length > b.length -> i++; a.length < b.length -> j++; else -> { i++; j++ } }
        }
        return edits + (a.length - i) + (b.length - j) <= 1
    }

    /** Ranked search with synonyms ("combine" finds Merge) and one-typo tolerance on longer words. */
    fun search(query: String): List<Tool> {
        val terms = query.trim().lowercase().split(" ").filter { it.isNotBlank() }
        if (terms.isEmpty()) return emptyList()
        return tools.map { tool ->
            val name = tool.name.lowercase()
            val hay = "${tool.name} ${tool.description} ${tool.category.title} ${tool.keywords}".lowercase()
            val words = hay.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.toSet()
            var score = 0
            terms.forEach { term ->
                val alternatives = listOf(term) + synonyms[term].orEmpty()
                var best = 0
                alternatives.forEachIndexed { index, alt ->
                    val weight = if (index == 0) 1 else 0 // synonyms count a little less
                    var s = 0
                    if (name.startsWith(alt)) s += 5
                    if (name.contains(alt)) s += 3
                    if (hay.contains(alt)) s += 1
                    if (s == 0 && alt.length >= 4 && words.any { editDistanceAtMostOne(alt, it) }) s = 1 // typo
                    if (weight == 0 && s > 1) s -= 1
                    if (s > best) best = s
                }
                score += best
            }
            tool to score
        }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
}
