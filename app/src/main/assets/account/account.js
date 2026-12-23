// Tells the app whether this browser is signed in to YouTube. Only yes or no leaves the page:
// these cookies exist while an account is signed in, and their values are never read out.
const report = () => {
  const signedIn = /(^|; )(SAPISID|__Secure-[13]PAPISID)=/.test(document.cookie);
  browser.runtime.sendNativeMessage("account", { signedIn }).catch(() => {});
};
// Repeated, because the app may still be connecting when the first page loads.
[0, 2000, 6000].forEach(delay => setTimeout(report, delay));
