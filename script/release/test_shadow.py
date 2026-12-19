import unittest
from shadow import reason, inventory


class SelectionTest(unittest.TestCase):
    def setUp(self):
        self.cases = inventory()
        self.case = self.cases['RA-002']
        self.now = dict(schema=1, line='main', source='production-clone', snapshot='123',
                        frontend='fe', backend='be', config='a', suite='aa')
        self.past = dict(self.now, status='PASSED', cases={'RA-002':dict(actual='PASSED')})

    def test_exact(self):
        self.assertEqual('would-reuse', reason(self.case,self.now,self.past))

    def test_mandatory(self):
        self.assertEqual('mandatory', reason(self.cases['RA-001'],self.now,self.past))
        self.assertEqual('mandatory', reason(self.case,self.now,self.past,True))
        self.assertEqual('mandatory', reason(dict(self.case,always=True),self.now,self.past))

    def test_invalidate_every_input(self):
        for key in self.now:
            with self.subTest(key=key):
                self.assertNotEqual('would-reuse', reason(self.case,self.now,dict(self.past,**{key:'changed'})))

    def test_unknown_or_failed(self):
        for prev in [None,{},dict(self.past,status='FAILED'),dict(self.past,cases={}),
                     dict(self.past,cases={'RA-002':dict(actual='BLOCKED')})]:
            self.assertNotEqual('would-reuse',reason(self.case,self.now,prev))

    def test_release_proof(self):
        from verify_report import validate
        proof = dict(run=1,attempt=3,sha='a',branch='main')
        images = dict(sha='a',frontend='a',backend='b')
        data = dict(self.past,run='1',attempt='3',sha='a',suite='a',line='refs/heads/main',
                    frontend='reg/frontend@a',backend='reg/backend@b',
                    cases={key:dict(id=key,miss=False,actual='PASSED') for key in inventory()})
        validate(data,proof,images,'reg')
        for change in [dict(attempt='2'),dict(suite='wrong'),dict(status='FAILED'),dict(run='2'),dict(line='main'),dict(status='BLOCKED'),dict(cases={}),
                       dict(source='integration'),dict(frontend='other')]:
            with self.assertRaises(SystemExit):
                validate(dict(data,**change),proof,images,'reg')
