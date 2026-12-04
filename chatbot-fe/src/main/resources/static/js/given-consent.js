(function () {
    'use strict';
    var modal = document.getElementById('givenConsentModal');
    if (!modal) return;
    var status = document.getElementById('givenConsentStatus');
    var records = document.getElementById('givenConsentRecords');
    var retry = document.getElementById('retryGivenConsent');
    var pending;

    function date(value) {
        if (!value) return 'Not specified';
        var parsed = new Date(value);
        return isNaN(parsed.getTime()) ? 'Not specified' : parsed.toLocaleString(undefined, {
            day: 'numeric', month: 'short', year: 'numeric', hour: 'numeric', minute: '2-digit'
        });
    }

    function element(tag, className, text) {
        var node = document.createElement(tag);
        if (className) node.className = className;
        if (text) node.textContent = text;
        return node;
    }

    function detail(list, label, value) {
        var term = document.createElement('dt');
        var description = document.createElement('dd');
        term.textContent = label;
        description.textContent = value || 'Not specified';
        list.appendChild(term);
        list.appendChild(description);
    }

    async function load() {
        if (pending) pending.abort();
        var controller = new AbortController();
        pending = controller;
        records.replaceChildren();
        status.textContent = 'Loading your given consents...';
        status.className = 'text-muted';
        records.setAttribute('aria-busy', 'true');
        retry.hidden = true;
        try {
            var response = await fetch(modal.dataset.consentUrl, {
                cache: 'no-store', credentials: 'same-origin', signal: controller.signal,
                headers: { Accept: 'application/json' }
            });
            if (response.redirected) throw new Error('Your session has expired. Sign in again to view your consents.');
            var data = await response.json();
            if (!response.ok) throw new Error(data.message || 'Unable to load your consents. Please try again.');
            if (Array.isArray(data.notices)) {
                status.textContent = data.notices.length ? 'Your own registration consent' : 'No registration consent was found for your account.';
                data.notices.forEach(function (notice) { records.appendChild(noticeCard(notice)); });
                return;
            }
            if (!Array.isArray(data.consents)) throw new Error('Unable to load your consents. Please try again.');
            status.textContent = data.consents.length ? data.consents.length + (data.consents.length === 1 ? ' consent for this application' : ' consents for this application') : 'You have not given any consent for this application yet.';
            data.consents.forEach(function (consent) {
                var purpose = consent.consentPurpose || {};
                var unit = consent.businessUnit || {};
                var process = consent.businessProcess || {};
                var processing = consent.processingPurpose || {};
                var card = document.createElement('article');
                card.className = 'consent-record';
                var rule = consent.businessProcessRule || {};
                var header = element('div', 'consent-card-header');
                var titleRow = element('div', 'consent-card-title-row');
                var title = element('div');
                title.appendChild(element('h6', 'consent-card-title', purpose.name || 'Consent details'));
                title.appendChild(element('p', 'consent-card-org', unit.name || ''));
                titleRow.appendChild(title);
                var state = consent.status || 'unknown';
                var stateLabel = state === 'accepted' ? 'Active' : state.replace(/_/g, ' ').replace(/^./, function (letter) { return letter.toUpperCase(); });
                titleRow.appendChild(element('span', 'consent-status ' + (state === 'accepted' ? 'active' : 'inactive'), stateLabel));
                header.appendChild(titleRow);
                var policies = element('div', 'consent-policy-tags');
                policies.appendChild(element('span', 'consent-policy-tag', typeof rule.mandatory === 'boolean' ? (rule.mandatory ? 'Mandatory consent' : 'Optional consent') : 'Consent type not specified'));
                policies.appendChild(element('span', 'consent-policy-tag', typeof rule.reconsentableByPrincipal === 'boolean' ? (rule.reconsentableByPrincipal ? 'Reconsentable' : 'Not reconsentable') : 'Reconsent policy not specified'));
                policies.appendChild(element('span', 'consent-policy-tag', typeof rule.revocableByPrincipal === 'boolean' ? (rule.revocableByPrincipal ? 'Revocable' : 'Not revocable') : 'Revocation policy not specified'));
                header.appendChild(policies);
                card.appendChild(header);

                var body = element('div', 'consent-card-body');
                body.appendChild(element('h6', 'consent-section-label', 'Purpose & processing'));
                var list = document.createElement('dl');
                detail(list, 'Notice / process', (process.name || 'Not specified') + (process.version != null ? ' · Version ' + process.version : ''));
                detail(list, 'Consent purpose', purpose.description);
                detail(list, 'Processing purpose', processing.name);
                detail(list, 'Processing details', processing.description);
                body.appendChild(list);
                if (consent.forMinor === true) {
                    body.appendChild(element('h6', 'consent-section-label', 'Parent / guardian consent'));
                    var guardian = consent.guardian || {};
                    var parentList = document.createElement('dl');
                    detail(parentList, 'Consent given for', 'Child / minor');
                    detail(parentList, 'Parent / guardian name', guardian.name);
                    detail(parentList, 'Email address', guardian.email);
                    if (guardian.emailVerified === true) detail(parentList, 'Email verification', 'Verified with email OTP');
                    var relationship = guardian.relationship === 'parent' ? 'Parent' : guardian.relationship === 'lawful_guardian' ? 'Lawful guardian' : guardian.relationship;
                    detail(parentList, 'Relationship', relationship);
                    detail(parentList, 'Verification method', guardian.verificationMethod ? guardian.verificationMethod.replace(/_/g, ' ') : 'Not recorded');
                    detail(parentList, 'Verification status', guardian.mode === 'DEMO_ONLY' ? 'Demo only — identity and guardianship unverified' : guardian.identityVerified === true ? 'Identity verified' : 'Not recorded as verified');
                    detail(parentList, 'Recorded on', date(guardian.recordedAt));
                    body.appendChild(parentList);
                    if (!guardian.name && !guardian.email) {
                        body.appendChild(element('p', 'text-muted', 'Parent / guardian details were not recorded with this consent.'));
                    }
                }
                body.appendChild(element('h6', 'consent-section-label', 'Data you have shared'));
                var attributes = element('div', 'consent-data-tags');
                (consent.userAttributeNames && consent.userAttributeNames.length ? consent.userAttributeNames : ['Not specified']).forEach(function (name) {
                    attributes.appendChild(element('span', 'consent-data-tag', name));
                });
                body.appendChild(attributes);
                var dates = element('div', 'consent-dates');
                function dateItem(label, value) {
                    var item = element('div');
                    item.appendChild(element('span', 'consent-date-label', label));
                    item.appendChild(element('span', 'consent-date-value', date(value)));
                    dates.appendChild(item);
                }
                dateItem('Given on', consent.insertedAt);
                dateItem('Expires on', consent.expiresAt);
                body.appendChild(dates);
                card.appendChild(body);
                var actions = consent.actions || {};
                if (actions.unavailableMessage) {
                    var notice = document.createElement('p');
                    notice.className = 'consent-card-actions text-muted mb-0';
                    notice.textContent = actions.unavailableMessage;
                    card.appendChild(notice);
                }
                if (actions.updateUrl || actions.revokeUrl) {
                    var links = document.createElement('div');
                    links.className = 'consent-card-actions';
                    links.appendChild(element('span', 'consent-action-note', 'Manage your permissions · Opens in a new tab'));
                    function actionLink(url, label, style) {
                        if (!url) return;
                        var target;
                        try { target = new URL(url); } catch (error) { return; }
                        if (target.protocol !== 'http:' && target.protocol !== 'https:') return;
                        var link = document.createElement('a');
                        link.href = target.href;
                        link.textContent = label;
                        link.className = 'btn ' + style;
                        link.target = '_blank';
                        link.rel = 'noopener noreferrer';
                        link.referrerPolicy = 'no-referrer';
                        links.appendChild(link);
                    }
                    actionLink(actions.updateUrl, 'Update consent', 'btn-primary');
                    actionLink(actions.revokeUrl, 'Revoke consent', 'btn-outline-danger');
                    card.appendChild(links);
                }
                records.appendChild(card);
            });
        } catch (error) {
            if (controller.signal.aborted) return;
            records.replaceChildren();
            status.textContent = error instanceof Error ? error.message : 'Unable to load your consents. Please try again.';
            status.className = 'text-danger';
            retry.hidden = false;
        } finally {
            if (pending === controller) {
                pending = null;
                records.setAttribute('aria-busy', 'false');
            }
        }
    }
    function noticeCard(notice, childName) {
        var template = notice.template || {};
        var card = element('article', 'consent-record');
        var header = element('div', 'consent-card-header');
        header.appendChild(element('h6', 'consent-card-title', template.name || 'Registration consent notice'));
        if (childName) header.appendChild(element('p', 'consent-card-org', 'Child: ' + childName));
        header.appendChild(element('span', 'consent-status active', 'Consent given'));
        card.appendChild(header);
        var body = element('div', 'consent-card-body');
        var info = document.createElement('dl');
        detail(info, 'Organisation', template.organizationName);
        detail(info, 'Notice version', template.version != null ? String(template.version) : 'Not specified');
        detail(info, 'Given on', date(notice.givenAt));
        if (template.grantDescription) detail(info, 'Why consent was requested', template.grantDescription);
        body.appendChild(info);
        body.appendChild(element('h6', 'consent-section-label', 'Activities agreed to'));
        (notice.activities || []).forEach(function (activity) {
            var block = element('div', 'mb-3');
            block.appendChild(element('strong', '', activity.name || activity.purposeName || 'Activity'));
            if (activity.description) block.appendChild(element('p', 'mb-1', activity.description));
            if (activity.status && activity.status !== 'accepted') block.appendChild(element('p', 'text-muted mb-1', 'Current status: ' + activity.status));
            body.appendChild(block);
        });
        card.appendChild(body);
        return card;
    }
    async function loadGuardianConsents() {
        var target = document.getElementById('guardianGivenConsentRecords');
        var message = document.getElementById('guardianGivenConsentStatus');
        target.replaceChildren();
        message.textContent = '';
        try {
            var response = await fetch(modal.dataset.guardianConsentUrl, { cache: 'no-store', credentials: 'same-origin', headers: { Accept: 'application/json' } });
            if (response.status === 403) return;
            if (!response.ok || response.redirected) throw new Error('Unable to load consents given for children.');
            var data = await response.json();
            if (!Array.isArray(data.consents)) throw new Error('Unable to load consents given for children.');
            if (!data.consents.length) return;
            target.appendChild(element('h6', 'consent-section-label mt-4', 'Consent given for children'));
            data.consents.forEach(function (entry) {
                target.appendChild(noticeCard(entry.notice || {}, entry.childName || 'Not specified'));
            });
        } catch (error) {
            message.textContent = 'Unable to load consents given for children. Please try again.';
            message.className = 'text-danger';
            retry.hidden = false;
        }
    }
    $(modal).on('show.bs.modal', function () { load(); loadGuardianConsents(); });
    $(modal).on('hidden.bs.modal', function () {
        if (pending) pending.abort();
    });
    retry.addEventListener('click', function () { load(); loadGuardianConsents(); });
    // Refresh statuses after the user returns from the consent action page.
    window.addEventListener('focus', function () {
        if (modal.classList.contains('show') && !pending) load();
    });
})();
