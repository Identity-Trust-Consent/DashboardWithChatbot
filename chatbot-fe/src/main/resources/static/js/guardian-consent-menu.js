(function () {
    var activationAlert = document.getElementById('guardianActivationAlert');
    var activationMessage = document.getElementById('guardianActivationMessage');
    var fragment = new URLSearchParams(window.location.hash.slice(1));
    var childName = fragment.get('guardianActivated');
    if (activationAlert && activationMessage && childName) {
        activationMessage.textContent = childName + ' is activated now.';
        activationAlert.hidden = false;
        fragment.delete('guardianActivated');
        var remaining = fragment.toString();
        window.history.replaceState(window.history.state, '', window.location.pathname + window.location.search + (remaining ? '#' + remaining : ''));
    }

    // Restore the confirmation from saved consent records on every dashboard visit.
    if (activationAlert && activationMessage) {
        fetch(activationAlert.getAttribute('data-given-url'), { credentials: 'same-origin', cache: 'no-store' })
            .then(function (response) { return response.ok ? response.json() : null; })
            .then(function (result) {
                var names = [];
                (result && Array.isArray(result.consents) ? result.consents : []).forEach(function (entry) {
                    if (entry.childName && names.indexOf(entry.childName) === -1) names.push(entry.childName);
                });
                if (names.length) {
                    activationMessage.textContent = names.map(function (name) { return name + ' is activated now.'; }).join(' ');
                    activationAlert.hidden = false;
                }
            })
            .catch(function () { /* Keep any confirmation received after submission. */ });
    }

    var link = document.getElementById('guardianConsentLink');
    if (!link) return;

    fetch(link.getAttribute('data-eligibility-url'), { credentials: 'same-origin', cache: 'no-store' })
        .then(function (response) { return response.ok ? response.json() : null; })
        .then(function (result) { link.hidden = !(result && result.eligible === true); })
        .catch(function () { link.hidden = true; });
})();
