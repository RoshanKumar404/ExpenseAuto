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

  // 2. Interactive app screen preview tabs
  var tabButtons = document.querySelectorAll("[data-preview]");
  var screens = document.querySelectorAll(".mock-screen");

  tabButtons.forEach(function (btn) {
    btn.addEventListener("click", function () {
      var target = btn.getAttribute("data-preview");
      tabButtons.forEach(function (item) {
        item.setAttribute("aria-selected", String(item === btn));
      });
      screens.forEach(function (panel) {
        panel.classList.toggle("is-active", panel.id === "preview-" + target);
      });
    });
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
