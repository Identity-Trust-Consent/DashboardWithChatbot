(function () {
    var link = document.getElementById('guardianConsentLink');
    if (!link) return;

    fetch(link.getAttribute('data-eligibility-url'), { credentials: 'same-origin', cache: 'no-store' })
        .then(function (response) { return response.ok ? response.json() : null; })
        .then(function (result) { link.hidden = !(result && result.eligible === true); })
        .catch(function () { link.hidden = true; });
})();
