(function () {
  "use strict";

  // 1. Accessible mobile menu toggle
  var navToggle = document.getElementById("nav-toggle");
  var primaryNav = document.getElementById("primary-nav");

  if (navToggle && primaryNav) {
    navToggle.addEventListener("click", function () {
      var expanded = navToggle.getAttribute("aria-expanded") === "true";
      navToggle.setAttribute("aria-expanded", String(!expanded));
      primaryNav.classList.toggle("is-open", !expanded);
    });

    primaryNav.querySelectorAll("a").forEach(function (link) {
      link.addEventListener("click", function () {
        navToggle.setAttribute("aria-expanded", "false");
        primaryNav.classList.remove("is-open");
      });
    });
  }

  // 2. Interactive Hero Phone Screenshot Switcher
  var HERO_VIEWS = {
    cards: {
      src: "./media/screen-home-cards.jpeg",
      alt: "ExpenseAuto Home screen showing separate Bank & debit card and Credit card balances",
      caption: "Home: Bank & Debit card on top, Credit Card below, both synced from SMS."
    },
    charts: {
      src: "./media/screen-analytics-charts.jpeg",
      alt: "Monthly Bank & debit trend chart and Credit card expenses & repayments chart",
      caption: "Monthly Graphs: Separate charts for Bank cashflow and Credit Card spend."
    },
    history: {
      src: "./media/screen-transaction-details.jpeg",
      alt: "Transaction details modal showing Account, Type, Payment mode UPI, and Reported balance",
      caption: "Tap any row in History to see its payment mode, balance, and time zone."
    }
  };

  var tabButtons = document.querySelectorAll("[data-preview]");
  var heroScreenImg = document.getElementById("hero-screen-img");
  var heroScreenCaption = document.getElementById("hero-screen-caption");

  tabButtons.forEach(function (btn) {
    btn.addEventListener("click", function () {
      var target = btn.getAttribute("data-preview");
      var view = HERO_VIEWS[target];
      if (!view) return;
      tabButtons.forEach(function (item) {
        item.setAttribute("aria-selected", String(item === btn));
      });
      if (heroScreenImg) {
        heroScreenImg.src = view.src;
        heroScreenImg.alt = view.alt;
      }
      if (heroScreenCaption) {
        heroScreenCaption.textContent = view.caption;
      }
    });
  });

  // 2b. Accessible Screenshot Gallery Lightbox
  var GALLERY_ITEMS = [
    {
      src: "./media/screen-home-cards.jpeg",
      title: "Home Screen",
      caption: "Bank balance (A/c 746) synced from SMS on top, Credit Card (6009) due and Avl limit below."
    },
    {
      src: "./media/screen-analytics-charts.jpeg",
      title: "Monthly Graphs",
      caption: "Two separate November 2026 daily trend graphs for Bank cashflow and Credit Card spend."
    },
    {
      src: "./media/screen-history-tags.jpeg",
      title: "History & Badges",
      caption: "Filter All accounts, Bank / Debit, or Credit Card with an account badge on every row."
    },
    {
      src: "./media/screen-transaction-details.jpeg",
      title: "Transaction Details",
      caption: "Tap any row in History to see Account, Direction, Payment mode (UPI), Balance & Time zone."
    },
    {
      src: "./media/screen-bank-filter.jpeg",
      title: "Bank Filter",
      caption: "Choose the banks you actually use (HDFC, SBI, ICICI, Axis, Kotak, PNB, BOB, Canara Bank)."
    },
    {
      src: "./media/screen-categories.jpeg",
      title: "Categories",
      caption: "Preloaded categories for Bills, Food, Groceries, Health, Salary & more."
    },
    {
      src: "./media/screen-splash.jpeg",
      title: "Startup Screen",
      caption: "Simple offline launch screen before opening your home view."
    }
  ];

  var lightbox = document.getElementById("lightbox");
  var lightboxTitle = document.getElementById("lightbox-title");
  var lightboxImg = document.getElementById("lightbox-img");
  var lightboxCaption = document.getElementById("lightbox-caption");
  var lightboxPrev = document.getElementById("lightbox-prev");
  var lightboxNext = document.getElementById("lightbox-next");
  var lightboxClose = document.getElementById("lightbox-close");
  var galleryTriggers = document.querySelectorAll("[data-gallery-index]");
  var currentGalleryIndex = 0;
  var lastFocusedTrigger = null;

  function renderLightbox(idx) {
    var item = GALLERY_ITEMS[idx];
    if (!item || !lightboxImg || !lightboxTitle || !lightboxCaption) return;
    currentGalleryIndex = idx;
    lightboxTitle.textContent = item.title;
    lightboxImg.src = item.src;
    lightboxImg.alt = item.title + " — " + item.caption;
    lightboxCaption.textContent = item.caption;
  }

  function openLightbox(idx, triggerEl) {
    if (!lightbox) return;
    lastFocusedTrigger = triggerEl || document.activeElement;
    renderLightbox(idx);
    lightbox.classList.add("is-open");
    lightbox.setAttribute("aria-hidden", "false");
    if (lightboxClose) lightboxClose.focus();
  }

  function closeLightbox() {
    if (!lightbox) return;
    lightbox.classList.remove("is-open");
    lightbox.setAttribute("aria-hidden", "true");
    if (lastFocusedTrigger && typeof lastFocusedTrigger.focus === "function") {
      lastFocusedTrigger.focus();
    }
  }

  galleryTriggers.forEach(function (btn) {
    btn.addEventListener("click", function () {
      var idx = parseInt(btn.getAttribute("data-gallery-index") || "0", 10);
      openLightbox(idx, btn);
    });
  });

  if (lightboxPrev) {
    lightboxPrev.addEventListener("click", function () {
      renderLightbox((currentGalleryIndex - 1 + GALLERY_ITEMS.length) % GALLERY_ITEMS.length);
    });
  }
  if (lightboxNext) {
    lightboxNext.addEventListener("click", function () {
      renderLightbox((currentGalleryIndex + 1) % GALLERY_ITEMS.length);
    });
  }
  if (lightboxClose) {
    lightboxClose.addEventListener("click", closeLightbox);
  }
  if (lightbox) {
    lightbox.addEventListener("click", function (event) {
      if (event.target === lightbox) closeLightbox();
    });
  }
  document.addEventListener("keydown", function (event) {
    if (!lightbox || !lightbox.classList.contains("is-open")) return;
    if (event.key === "Escape") closeLightbox();
    if (event.key === "ArrowLeft") renderLightbox((currentGalleryIndex - 1 + GALLERY_ITEMS.length) % GALLERY_ITEMS.length);
    if (event.key === "ArrowRight") renderLightbox((currentGalleryIndex + 1) % GALLERY_ITEMS.length);
  });

  // 3. Interactive On-Device Load-Balancer Parser Sandbox
  var SAMPLES = {
    "bank-upi":
      "Dear customer, Acct XXX746 Dr. INR 20.00 on 16/11/26 to SOHAN: UPI :048359349430; BAL INR 1,433,33",
    "cc-spend":
      "INR 20.00 spent on CanaraBank CreditCard XX6009: BINAMUNDA on 26-NOV-26 15:31:09.Ref.153108860894. Avl limit INR 98,131.00.If fraud,dial 1930",
    "cc-repay":
      "Payment of INR 1,869.00 received towards CanaraBank CreditCard XX6009. Avl limit INR 1,00,000.00.",
    "otp-guard":
      "OTP 482910 for payment of INR 25,000.00 on CanaraBank CreditCard XX6009. Do not share OTP with anyone."
  };

  var smsInput = document.getElementById("sms-sample-input");
  var parseBtn = document.getElementById("parse-btn");
  var sampleChips = document.querySelectorAll("[data-sample]");

  var resRoute = document.getElementById("res-route");
  var resDirection = document.getElementById("res-direction");
  var resMode = document.getElementById("res-mode");
  var resBalance = document.getElementById("res-balance");
  var resAccount = document.getElementById("res-account");
  var resMerchant = document.getElementById("res-merchant");

  function normalizeNumberText(text) {
    var fixedDecimalComma = text.replace(/(\d,\d{3}),(\d{2})(?![\d.,])/g, "$1.$2");
    return fixedDecimalComma.replace(/(\d),(?=\d)/g, "$1");
  }

  function formatRupees(numStr) {
    var val = Number(numStr);
    if (!isFinite(val)) return "—";
    return "₹" + val.toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  function parseNotificationPreview(rawText) {
    var clean = normalizeNumberText(String(rawText || "").replace(/\s+/g, " ").trim());
    var lower = clean.toLowerCase();

    var hasOtp = /\botp\b|one time password|verification code|do not share/.test(lower);
    var hasCompletedVerb = /\b(debited|credited|spent|withdrawn|refunded|reversed)\b/.test(lower);
    if (!clean || (hasOtp && !hasCompletedVerb)) {
      return {
        route: "IGNORE (Blocked OTP / Noise)",
        direction: "UNKNOWN (₹0.00)",
        mode: "Ignored",
        balance: "None captured",
        account: "—",
        merchant: "—"
      };
    }

    var isCreditCard =
      /(credit\s*card|creditcard|cr\.?\s*card|avl\.?\s*limit|avail(?:able)?\s*(?:credit\s*)?limit)/.test(lower) &&
      !/(debited\s+from\s+(?:a\/c|acct|account)|(?:a\/c|acct|account)\s*[x*\d]+\s+dr\.?\b)/.test(lower);

    var isRepay =
      isCreditCard &&
      /(payment.*received|towards\s+[^.;]*credit\s*card|towards\s+[^.;]*creditcard|repayment|credited\s+to\s+(?:your\s+)?credit)/.test(lower);

    var isCredit = !isRepay && /\b(credited|credit|received|deposited)\b|\bcr\.?\s*(?:rs|inr|₹)/.test(lower.replace(/credit\s*card|creditcard/g, " "));
    var isDebit = !isRepay && /\b(debited|debit|spent|paid|withdrawn|dr\.?)\b/.test(lower.replace(/debit\s*card/g, " "));

    var amountMatch = clean.match(/(?:Rs\.?|INR|₹)[:\.-]?\s*(\d+(?:\.\d{1,2})?)/i);
    var amountFormatted = amountMatch ? formatRupees(amountMatch[1]) : "₹0.00";

    var direction = "UNKNOWN";
    if (isRepay) {
      direction = "CC_REPAYMENT (+ " + amountFormatted + ")";
    } else if (isDebit) {
      direction = "DEBIT (- " + amountFormatted + ")";
    } else if (isCredit) {
      direction = "CREDIT (+ " + amountFormatted + ")";
    }

    var mode = "Bank";
    if (isCreditCard) {
      mode = "Credit Card";
    } else if (/\bUPI\b|upi\s*[:/\-]/i.test(clean)) {
      mode = "UPI";
    } else if (/\bIMPS\b/i.test(clean)) {
      mode = "IMPS";
    } else if (/\bNEFT\b/i.test(clean)) {
      mode = "NEFT";
    } else if (/\bATM\b/i.test(clean)) {
      mode = "ATM";
    } else if (/\bdebit\s*card\b/i.test(clean)) {
      mode = "Debit Card";
    }

    var balText = "None";
    if (isCreditCard) {
      var limMatch = clean.match(/(?:avl\.?\s*(?:cr\.?\s*)?limit|avail(?:able)?\s*(?:credit\s*)?limit)(?:[^.;\n]{0,24}?)(?:Rs\.?|INR|₹)\s*(\d+(?:\.\d{1,2})?)/i);
      if (limMatch) balText = "Avl limit: " + formatRupees(limMatch[1]);
    } else {
      var balMatch = clean.match(/(?:avl\.?\s*bal|avail(?:able)?\s*bal|bal(?:ance)?)(?:[^.;\n]{0,24}?)(?:Rs\.?|INR|₹)\s*(\d+(?:\.\d{1,2})?)/i);
      if (balMatch) balText = "Bal: " + formatRupees(balMatch[1]);
    }

    var acctMatch = clean.match(/(?:a\/c|acct|creditcard|credit\s*card)\s*([x*]*\d{3,4})/i);
    var refMatch = clean.match(/(?:UPI\s*[:\.\/-]\s*(\d{10,14})|Ref\.?\s*[:\.-]?\s*([a-zA-Z0-9]{10,16}))/i);
    var refVal = refMatch ? (refMatch[1] || refMatch[2]) : "";

    var merchMatch = clean.match(/(?:CreditCard\s*[x*\d]+\s*:\s*([^.;\n]+?)(?:\s+on|\.|;|$)|to\s+([^.;:\n]+?)(?:[:;.]|\s+UPI|\s+on|\s+Bal|$))/i);
    var merchant = merchMatch ? (merchMatch[1] || merchMatch[2] || "").trim() : "Card / Bank";
    if (merchant) {
      merchant = merchant.charAt(0).toUpperCase() + merchant.slice(1).toLowerCase();
    }

    return {
      route: isCreditCard ? "CREDIT_CARD_DB" : "BANK_DEBIT_DB",
      direction: direction,
      mode: mode,
      balance: balText,
      account: acctMatch ? acctMatch[1].toUpperCase() : "—",
      merchant: refVal ? merchant + " · " + refVal : merchant
    };
  }

  function renderParsed() {
    if (!smsInput) return;
    var result = parseNotificationPreview(smsInput.value);
    resRoute.textContent = result.route;
    resDirection.textContent = result.direction;
    resMode.textContent = result.mode;
    resBalance.textContent = result.balance;
    resAccount.textContent = result.account;
    resMerchant.textContent = result.merchant;
  }

  sampleChips.forEach(function (chip) {
    chip.addEventListener("click", function () {
      var key = chip.getAttribute("data-sample");
      if (SAMPLES[key] && smsInput) {
        smsInput.value = SAMPLES[key];
      }
      sampleChips.forEach(function (c) {
        c.setAttribute("aria-pressed", String(c === chip));
      });
      renderParsed();
    });
  });

  if (parseBtn) {
    parseBtn.addEventListener("click", renderParsed);
  }
  if (smsInput) {
    smsInput.addEventListener("input", renderParsed);
    renderParsed();
  }

  // 4. Copy Release SHA-256 button
  var copyBtn = document.getElementById("copy-sha-btn");
  var shaEl = document.getElementById("release-sha");
  if (copyBtn && shaEl && navigator.clipboard) {
    copyBtn.addEventListener("click", function () {
      navigator.clipboard.writeText(shaEl.textContent.trim()).then(function () {
        var oldText = copyBtn.textContent;
        copyBtn.textContent = "Copied SHA-256";
        setTimeout(function () {
          copyBtn.textContent = oldText;
        }, 1800);
      });
    });
  }
})();
