import unittest
from gate import candidate

class ReleaseTest(unittest.TestCase):
    def setUp(self):
        self.base, self.fix, self.head, self.main = ('a'*40, 'b'*40, 'c'*40, 'd'*40)
        self.tag = 'v1.0.9.66'
        self.branch = 'hotfix/SMA-626-' + self.tag
        self.refs = {'tags/v1.0.9.65':self.base, 'tags/'+self.tag:self.head, 'heads/'+self.branch:self.head}
        self.manifest = dict(sha=self.head, base='v1.0.9.65', branch=self.branch, tag=self.tag, main_fix=self.fix)
        self.history = {(self.base,self.head),(self.fix,self.main)}

    def validate(self):
        return candidate(self.tag,self.head,self.main,self.base,self.manifest,self.refs.get,
                         lambda a,b:(a,b) in self.history)

    def test_hotfix(self):
        self.assertEqual(self.validate(),self.branch)

    def test_main(self):
        self.main = self.head
        self.manifest = {}
        self.assertEqual(self.validate(),'main')

    def test_reject(self):
        for key in self.manifest.copy():
            with self.subTest(key=key),self.assertRaises(SystemExit):
                self.setUp()
                self.manifest[key]='wrong'
                self.validate()

    def test_wrong_base(self):
        self.base='e'*40
        with self.assertRaises(SystemExit): self.validate()

    def test_wrong_branch_tip(self):
        self.refs['heads/'+self.branch]=self.main
        with self.assertRaises(SystemExit): self.validate()

    def test_missing_ancestry(self):
        self.history.clear()
        with self.assertRaises(SystemExit): self.validate()

    def test_moved_tag(self):
        self.refs['tags/'+self.tag]=self.base
        with self.assertRaises(SystemExit): self.validate()
